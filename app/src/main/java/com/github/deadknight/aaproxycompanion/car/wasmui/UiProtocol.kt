package com.github.deadknight.aaproxycompanion.car.wasmui

import org.json.JSONObject
import org.json.JSONArray

/** The guest sends data, never Android class names, URLs, intents or executable UI. */
internal object UiProtocol {
    val idPattern = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,79}")
    private val types = setOf("button", "navigate", "label", "toggle", "stepper", "select", "multi-select", "actions")
    fun id(s: String): String = s.also { require(idPattern.matches(it)) { "Invalid UI identifier" } }
    fun text(s: String, limit: Int = 100): String = s.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }.take(limit)
    fun array(a: JSONArray?, max: Int): List<JSONObject> {
        if (a == null) return emptyList()
        require(a.length() <= max) { "Too many UI elements" }
        return (0 until a.length()).map { a.getJSONObject(it) }
    }
    fun descriptor(j: JSONObject): JSONObject {
        require(j.optInt("ui_version") == 1)
        id(j.getString("root")); require(text(j.getString("title")).isNotBlank())
        return j
    }
    fun page(j: JSONObject, expected: String): JSONObject {
        require(j.optInt("ui_version") == 1 && j.getString("id") == expected)
        require(j.getString("template") in setOf("grid", "list"))
        require(text(j.getString("title")).isNotBlank())
        array(j.optJSONArray("header_actions"), 2).forEach { id(it.getString("id")); require(text(it.getString("title")).isNotBlank()) }
        val items = array(j.getJSONArray("items"), 64)
        require(items.map { id(it.getString("id")) }.toSet().size == items.size)
        items.forEach { item ->
            val type = item.getString("type")
            require(type in types && text(item.getString("title")).isNotBlank())
            if (type == "navigate") id(item.getString("page"))
            if (type in setOf("button", "toggle", "stepper", "select", "multi-select")) id(item.getString("action"))
            if (type == "stepper") {
                require(item.getInt("min") <= item.getInt("max") && item.getInt("step") > 0)
                require(item.getInt("value") in item.getInt("min")..item.getInt("max"))
            }
            if (type == "toggle") item.getBoolean("value")
            if (type in setOf("select", "multi-select")) {
                val options = array(item.getJSONArray("options"), 64)
                require(options.map { id(it.getString("id")) }.toSet().size == options.size)
                options.forEach { require(text(it.getString("title")).isNotBlank()) }
                if (type == "select") id(item.getString("value"))
                else {
                    val a = item.getJSONArray("value"); require(a.length() <= 64)
                    for (i in 0 until a.length()) id(a.getString(i))
                }
            }
            if (type == "actions") {
                val actions = array(item.getJSONArray("actions"), 2); require(actions.isNotEmpty())
                actions.forEach { id(it.getString("id")); require(text(it.getString("title")).isNotBlank()) }
            }
        }
        return j
    }
}
