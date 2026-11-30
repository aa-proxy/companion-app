package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.utils.displayName
import com.github.deadknight.aaproxycompanion.car.utils.shortSummary
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDiscoveryResponseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SdrInfoScreen(
    carContext: CarContext
) : Screen(carContext) {

    private var loading = false
    private var sdr: ServiceDiscoveryResponseDto? = null
    private var errorText: String? = null

    init {
        loadSdr()
    }

    override fun onGetTemplate(): Template {
        val title = carContext.getString(R.string.sdr_info)

        if (loading && sdr == null) {
            return MessageTemplate.Builder("Loading Service Discovery Response...")
                .setHeader(screenHeader(title))
                .build()
        }

        errorText?.let { error ->
            return MessageTemplate.Builder(error)
                .setHeader(screenHeader(title))
                .addAction(
                    Action.Builder()
                        .setTitle("Retry")
                        .setOnClickListener {
                            loadSdr()
                        }
                        .build()
                )
                .build()
        }

        val dto = sdr
            ?: return MessageTemplate.Builder("Service Discovery Response is not available yet.")
                .setHeader(screenHeader(title))
                .addAction(
                    Action.Builder()
                        .setTitle("Retry")
                        .setOnClickListener {
                            loadSdr()
                        }
                        .build()
                )
                .build()

        val listBuilder = ItemList.Builder()

        addOverviewRows(listBuilder, dto)

        dto.services.orEmpty().forEachIndexed { index, service ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("#${index + 1}  ${service.displayName()}")
                    .addText("Service id: ${service.id ?: "-"}")
                    .addText(service.shortSummary())
                    .setOnClickListener {
                        screenManager.push(
                            SdrServiceDetailScreen(
                                carContext = carContext,
                                serviceIndex = index + 1,
                                service = service
                            )
                        )
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setHeader(screenHeader(title))
            .setSingleList(listBuilder.build())
            .build()
    }

    private fun loadSdr() {
        if (loading) return

        loading = true
        errorText = null
        invalidate()

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                WService.call {
                    WService.instance().webApi.getSDR()
                }
            }

            when (result) {
                is ServiceResult.Success -> {
                    sdr = result.value
                    errorText = null
                }

                else -> {
                    errorText = "Failed to load Service Discovery Response."
                }
            }

            loading = false
            invalidate()
        }
    }

    private fun addOverviewRows(
        listBuilder: ItemList.Builder,
        dto: ServiceDiscoveryResponseDto
    ) {
        listBuilder.addItem(
            Row.Builder()
                .setTitle("Vehicle / Head Unit")
                .addText(
                    listOfNotNull(
                        dto.make?.takeIf { it.isNotBlank() },
                        dto.model?.takeIf { it.isNotBlank() },
                        dto.year?.toString()
                    ).joinToString(" ").ifBlank { "-" }
                )
                .addText("Services: ${dto.services.orEmpty().size}")
                .build()
        )

        dto.displayName?.takeIf { it.isNotBlank() }?.let {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Display name")
                    .addText(it)
                    .build()
            )
        }

        dto.driverPosition?.takeIf { it.isNotBlank() }?.let {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Driver position")
                    .addText(it)
                    .build()
            )
        }

        dto.headUnitMake?.takeIf { it.isNotBlank() }?.let { make ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Head unit")
                    .addText(
                        listOfNotNull(
                            make,
                            dto.headUnitModel?.takeIf { it.isNotBlank() }
                        ).joinToString(" ")
                    )
                    .addText(dto.headUnitSoftwareVersion ?: "")
                    .build()
            )
        }
    }

    private fun screenHeader(title: String): Header {
        return Header.Builder()
            .setTitle(title)
            .setStartHeaderAction(Action.BACK)
            .build()
    }
}