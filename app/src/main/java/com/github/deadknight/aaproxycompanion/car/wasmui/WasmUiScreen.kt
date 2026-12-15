package com.github.deadknight.aaproxycompanion.car.wasmui

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.*
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.github.deadknight.aaproxycompanion.R
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal data class UiModule(val registration: UiRegistration, val descriptor: JSONObject)
internal fun icon(context: CarContext, name: String): CarIcon {
    val res = WasmUiIcons.resource(name)
    return CarIcon.Builder(IconCompat.createWithResource(context, res)).build()
}
internal fun limit(context: CarContext, grid: Boolean): Int = runCatching {
    context.getCarService(ConstraintManager::class.java).getContentLimit(if (grid) ConstraintManager.CONTENT_LIMIT_TYPE_GRID else ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
}.getOrDefault(6).coerceIn(1, 64)

internal data class UiDiscoveryResult(val modules: List<UiModule>, val needsRetry: Boolean)

internal suspend fun discoverUi(context: CarContext, previous: List<UiModule>): UiDiscoveryResult {
    val keys = UiKeys(context)
    val eligible = mutableListOf<String>()
    val refreshed = linkedMapOf<String, UiModule>()
    // Let registration errors propagate; only a successful response can remove registrations.
    for (r in registrations().distinctBy { it.identity }) {
        val key = withContext(Dispatchers.IO) { keys.get(r) } ?: continue
        eligible.add(r.identity)
        val session = UiSession(r, key)
        try {
            refreshed[r.identity] = UiModule(r, UiProtocol.descriptor(session.command("ui:describe")))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A failed describe does not invalidate a previously authenticated descriptor.
            // New modules still need a successful authenticated describe before appearing.
        } finally {
            withContext(NonCancellable) { withTimeoutOrNull(3_000L) { session.close() } }
        }
    }
    return UiDiscoveryResult(
        reconcileUiDiscovery(previous, eligible, refreshed) { it.registration.identity },
        needsRetry = eligible.any { it !in refreshed }
    )
}

/** Shared across the native screen stack, serializes UI requests and prevents replay of a lost action. */
internal class UiConnection(private val context: CarContext, private val module: UiModule) {
    private val lock = Mutex()
    private var session: UiSession? = null
    suspend fun request(command: String): JSONObject = lock.withLock {
        val key = withContext(Dispatchers.IO) { UiKeys(context).get(module.registration) } ?: error("Pair on the phone first")
        val s = session ?: UiSession(module.registration, key).also { session = it }
        val result = try { s.command(command) } catch (e: Throwable) { session = null; throw e }
        check(!result.has("error")) { UiProtocol.text(result.optString("error", "Command refused"), 160) }
        result
    }
    suspend fun close() = lock.withLock { try { session?.close() } finally { session = null } }
}

@androidx.annotation.OptIn(androidx.car.app.annotations.ExperimentalCarApi::class)
internal class WasmUiScreen(
    context: CarContext, private val connection: UiConnection, private val pageId: String,
    private val depth: Int = 0, 
    private val localItems: List<JSONObject>? = null, private val localTitle: String = "Options",
    
) : Screen(context) {
    private var page: JSONObject? = null
    private var failure: String? = null
    private var polling: Job? = null
    private var actionJob: Job? = null
    private var offset = 0
    private var visible = false
    init {
        UiProtocol.id(pageId)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                visible = true
                if (localItems != null) return
                if (polling?.isActive == true) return
                polling = lifecycleScope.launch {
                    while (isActive && visible) {
                        if (actionJob?.isActive != true) refresh()
                        delay(5000)
                    }
                }
            }
            override fun onStop(owner: LifecycleOwner) { visible = false }
            override fun onDestroy(owner: LifecycleOwner) {
                polling?.cancel(); actionJob?.cancel()
                // Back out of the module: close the signed session promptly. Bounded cleanup only.
                if (depth == 0) CoroutineScope(Dispatchers.IO).launch { withTimeoutOrNull(3000) { connection.close() } }
            }
        })
    }
    private suspend fun refresh() {
        try {
            val next = UiProtocol.page(connection.request("ui:page:$pageId"), pageId)
            val changed = next.toString() != page?.toString() || failure != null
            page = next; failure = null
            if (changed && visible) invalidate()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            if (failure == null) { failure = "Connection unavailable. Reconnect or verify pairing."; if (visible) invalidate() }
        }
    }
    private fun notify(text: String) { CarToast.makeText(carContext, text, CarToast.LENGTH_SHORT).show() }
    private fun send(id: String, value: Any? = null) {
        if (actionJob?.isActive == true) { notify("Please wait for the previous command"); return }
        val action = JSONObject().put("id", UiProtocol.id(id)).apply { if (value != null) put("value", value) }
        val cmd = "ui:action:$action"
        if (cmd.toByteArray().size > 256) { notify("Action too large"); return }
        actionJob = lifecycleScope.launch {
            try {
                connection.request(cmd)
                if (localItems == null) refresh() else if (visible) screenManager.pop()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { notify(UiProtocol.text(e.message ?: "Command outcome unknown; refresh before retrying", 100)); if (localItems == null) refresh() else if (visible) screenManager.pop() }
        }
    }
    private fun navigate(id: String) {
        if (depth >= 3) { notify("Return to the previous menu to continue"); return }
        screenManager.push(WasmUiScreen(carContext, connection, UiProtocol.id(id), depth + 1))
    }
    private fun click(item: JSONObject, callback: () -> Unit): OnClickListener =
        if (item.optBoolean("parked")) ParkedOnlyOnClickListener.create { callback() } else OnClickListener { callback() }
    private fun enabled(item: JSONObject) = failure == null && item.optBoolean("enabled", true)
    private fun options(item: JSONObject) {
        if (depth >= 3) { notify("Return to the previous menu to continue"); return }
        val type = item.getString("type")
        val action = item.optString("action")
        val opts = when (type) {
            "stepper" -> listOf(
                JSONObject().put("id", "minus").put("title", "Decrease").put("icon", "minus").put("value", stepped(item, -1)),
                JSONObject().put("id", "plus").put("title", "Increase").put("icon", "plus").put("value", stepped(item, 1)))
            "actions" -> UiProtocol.array(item.getJSONArray("actions"), 2)
            else -> UiProtocol.array(item.getJSONArray("options"), 64)
        }.map { opt -> JSONObject().put("id", opt.getString("id")).put("type", "button").put("title", opt.getString("title"))
            .put("icon", opt.optString("icon")).put("parked", item.optBoolean("parked") || opt.optBoolean("parked"))
            .put("action", if (type == "actions") opt.getString("id") else action)
            .put("value", if (type == "stepper") opt.getInt("value") else opt.getString("id"))
            .put("text", when {
                type == "select" && item.optString("value") == opt.getString("id") -> "Selected"
                type == "multi-select" && (0 until item.getJSONArray("value").length()).any { item.getJSONArray("value").getString(it) == opt.getString("id") } -> "Selected — tap to remove"
                else -> ""
            }) }
        screenManager.push(WasmUiScreen(carContext, connection, pageId, depth + 1, opts, UiProtocol.text(item.getString("title"))))
    }
    private fun stepped(item: JSONObject, delta: Int): Int = (item.getInt("value").toLong() + delta.toLong() * item.getInt("step")).coerceIn(item.getInt("min").toLong(), item.getInt("max").toLong()).toInt()
    private fun activate(item: JSONObject) {
        if (!enabled(item)) return
        when (item.getString("type")) {
            "navigate" -> navigate(item.getString("page"))
            "button" -> send(item.getString("action"), item.opt("value"))
            "toggle" -> send(item.getString("action"), !item.getBoolean("value"))
            "stepper", "select", "multi-select", "actions" -> options(item)
        }
    }
    private fun detail(item: JSONObject): String {
        if (item.optString("text").isNotBlank()) return item.optString("text")
        return when (item.optString("type")) {
            "toggle" -> if (item.optBoolean("value")) "On" else "Off"
            "stepper" -> item.optString("value")
            "select" -> UiProtocol.array(item.optJSONArray("options"),64).firstOrNull { it.optString("id") == item.optString("value") }?.optString("title") ?: item.optString("value")
            "multi-select" -> "${item.optJSONArray("value")?.length() ?: 0} selected"
            else -> ""
        }
    }
    private fun row(item: JSONObject): Row {
        val b = Row.Builder().setTitle(UiProtocol.text(item.getString("title")))
        val type = item.getString("type")
        val text = UiProtocol.text(detail(item), 150)
        if (text.isNotEmpty()) b.addText(text)
        if (item.has("icon")) b.setImage(icon(carContext, item.optString("icon")), Row.IMAGE_TYPE_ICON)
        if (!enabled(item) || type == "label") return b.build()
        if (type == "toggle" && !item.optBoolean("parked")) {
            b.setToggle(Toggle.Builder { checked -> send(item.getString("action"), checked) }.setChecked(item.getBoolean("value")).build())
        } else if (type == "stepper" && carContext.carAppApiLevel >= 8 && !item.optBoolean("parked")) {
            b.addAction(Action.Builder().setIcon(icon(carContext, "minus")).setOnClickListener { send(item.getString("action"), stepped(item, -1)) }.build())
            b.addAction(Action.Builder().setIcon(icon(carContext, "plus")).setOnClickListener { send(item.getString("action"), stepped(item, 1)) }.build())
        } else if (type == "actions" && carContext.carAppApiLevel >= 8 && !item.optBoolean("parked")) {
            UiProtocol.array(item.getJSONArray("actions"), 2).forEach { a ->
                b.addAction(Action.Builder().setIcon(icon(carContext, a.optString("icon"))).setOnClickListener(click(a) { send(a.getString("id")) }).build())
            }
        } else {
            b.setOnClickListener(click(item) { activate(item) })
            if (type in setOf("navigate", "select", "multi-select", "stepper", "actions")) b.setBrowsable(true)
        }
        return b.build()
    }
    private fun grid(item: JSONObject): GridItem {
        val b = GridItem.Builder().setTitle(UiProtocol.text(item.getString("title")))
            .setImage(icon(carContext, item.optString("icon")), GridItem.IMAGE_TYPE_ICON)
        val detail = UiProtocol.text(detail(item), 100)
        if (detail.isNotEmpty()) b.setText(detail)
        if (enabled(item) && item.getString("type") != "label") b.setOnClickListener(click(item) { activate(item) })
        return b.build()
    }
    override fun onGetTemplate(): Template {
        val p = page
        val title = localTitle.takeIf { localItems != null } ?: p?.optString("title") ?: "WASM app"
        val isGrid = localItems == null && p?.optString("template") == "grid"
        val items = if (failure != null) listOf(JSONObject().put("id","offline").put("type","label").put("title","Connection unavailable").put("text",failure)) else localItems ?: p?.let { UiProtocol.array(it.getJSONArray("items"), 64) } ?: emptyList()
        val cap = limit(carContext, isGrid)
        val slice = if (items.size <= cap || cap < 3) items.take(cap) else {
            val count = cap - 2
            offset = offset.coerceIn(0, ((items.size - 1) / count) * count)
            buildList {
                addAll(items.drop(offset).take(count))
                if (offset > 0) add(JSONObject().put("id", "_prev").put("type", "button").put("title", "Previous").put("icon", "back"))
                if (offset + count < items.size) add(JSONObject().put("id", "_next").put("type", "button").put("title", "More"))
            }
        }
        val list = ItemList.Builder()
        if (slice.isEmpty() && !isGrid) list.addItem(Row.Builder().setTitle(failure ?: "Loading…").build())
        for (item in slice) {
            val direction = when (item.optString("id")) { "_prev" -> -1; "_next" -> 1; else -> 0 }
            if (direction != 0) {
                val cb = OnClickListener { offset = (offset + direction * (cap - 2)).coerceAtLeast(0); invalidate() }
                if (isGrid) list.addItem(GridItem.Builder().setTitle(item.getString("title")).setImage(icon(carContext,item.optString("icon")),GridItem.IMAGE_TYPE_ICON).setOnClickListener(cb).build())
                else list.addItem(Row.Builder().setTitle(item.getString("title")).setOnClickListener(cb).build())
            } else if (isGrid) list.addItem(grid(item)) else list.addItem(row(item))
        }
        val headerBuilder = Header.Builder().setTitle(UiProtocol.text(title)).setStartHeaderAction(Action.BACK)
        if (localItems == null && failure == null) UiProtocol.array(p?.optJSONArray("header_actions"), 2).forEach { a ->
            if (a.optBoolean("enabled", true)) headerBuilder.addEndHeaderAction(Action.Builder()
                .apply { if (a.optString("icon").isNotEmpty()) setIcon(icon(carContext,a.optString("icon"))) else setTitle(UiProtocol.text(a.getString("title"), 24)) }
                .setOnClickListener(click(a) { send(a.getString("id")) }).build())
        }
        val header = headerBuilder.build()
        return if (isGrid) GridTemplate.Builder().setHeader(header).setSingleList(list.build()).build()
        else ListTemplate.Builder().setHeader(header).setSingleList(list.build()).build()
    }
}
