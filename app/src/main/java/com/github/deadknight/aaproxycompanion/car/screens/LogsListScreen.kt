package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.data.LogsRepository
import com.github.deadknight.aaproxycompanion.car.utils.AALogFormatter

class LogsListScreen(
    carContext: CarContext,
    private val repository: LogsRepository,
    private val tab: LogsRepository.LogTab
) : Screen(carContext) {

    private var isLive = true
    private var newestFirst = true

    private val refreshListener: () -> Unit = {
        if (isLive) {
            invalidate()
        }
    }

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> {
                repository.addListener(refreshListener)
                repository.start()
            }
            Lifecycle.Event.ON_STOP -> {
                repository.removeListener(refreshListener)
            }
            Lifecycle.Event.ON_DESTROY -> {
                repository.removeListener(refreshListener)
                repository.stop()
            }
            else -> Unit
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }

    private fun getVisibleLines(): List<String> {
        val base = repository.getLines(tab).takeLast(100)
        return if (newestFirst) base.asReversed() else base
    }

    override fun onGetTemplate(): Template {
        val lines = getVisibleLines()

        val items = ItemList.Builder()
        lines.forEachIndexed { index, line ->
            if (tab == LogsRepository.LogTab.AA_PROXY) {
                val rowData = AALogFormatter.format(line)

                items.addItem(
                    Row.Builder()
                        .setTitle(rowData.title)
                        .apply {
                            rowData.text?.let { addText(it) }
                        }
                        .setOnClickListener {
                            screenManager.push(
                                LogDetailScreen(
                                    carContext = carContext,
                                    title = rowData.title,
                                    body = rowData.raw
                                )
                            )
                        }
                        .build()
                )
            } else {
                items.addItem(
                    Row.Builder()
                        .setTitle("${tab.title} ${index + 1}")
                        .addText(line.take(80))
                        .setOnClickListener {
                            screenManager.push(
                                LogDetailScreen(
                                    carContext = carContext,
                                    title = tab.title,
                                    body = line
                                )
                            )
                        }
                        .build()
                )
            }
        }

        return ListTemplate.Builder()
            .setSingleList(items.build())
            .setHeader(
                Header.Builder()
                    .setTitle(
                        buildString {
                            append(tab.title)
                            if (!isLive) append(carContext.getString(R.string.aa_paused))
                            append(if (newestFirst) carContext.getString(R.string.aa_newest) else carContext.getString(R.string.aa_oldest))
                        }
                    )
                    .setStartHeaderAction(Action.BACK)
                    .addEndHeaderAction(
                        Action.Builder()
                            .setTitle(if (isLive) carContext.getString(R.string.aa_pause) else carContext.getString(R.string.aa_resume))
                            .setOnClickListener {
                                isLive = !isLive
                                invalidate()
                            }
                            .build()
                    )
                    .addEndHeaderAction(
                        Action.Builder()
                            .setTitle(if (newestFirst) carContext.getString(R.string.aa_top) else carContext.getString(R.string.aa_bottom))
                            .setOnClickListener {
                                newestFirst = !newestFirst
                                invalidate()
                            }
                            .build()
                    )
                    .build()
            )
            .build()
    }
}