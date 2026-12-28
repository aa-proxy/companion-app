package com.github.deadknight.aaproxycompanion.ui.ev

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.unit.dp
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.apis.models.RoadLoadPreview
import com.github.deadknight.aaproxycompanion.service.apis.models.RoadLoadPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoadLoadPanel(variant: String, variantId: String?, cd: Double?, manual: Boolean, linear: Double?, mass: String, area: String, vm: EvViewModel, enabled: Boolean) {
    var metric by remember { mutableStateOf(0) }
    var tyreMode by vm.tyreMode
    var grade by vm.tyreGrade
    var front by vm.tyreFront
    var rear by vm.tyreRear
    var share by vm.tyreFrontShare
    var crr by vm.tyreCrr
    var roadLoadModel by vm.roadLoadModel
    val tyreKeys = listOf(tyreMode, grade, front, rear, share, crr)
    var retry by remember { mutableStateOf(0) }
    var data by remember(variant, variantId, cd, manual, linear, mass, area, retry, tyreKeys) { mutableStateOf<RoadLoadPreview?>(null) }
    var status by remember(variant, variantId, cd, manual, linear, mass, area, retry, tyreKeys) { mutableStateOf("Calculating…") }
    LaunchedEffect(variant, variantId, cd, manual, linear, mass, area, retry, tyreKeys) {
        if (variant.isBlank() || cd == null || !cd.isFinite() || cd <= 0 || cd > 2) { status="Enter a valid drag coefficient."; return@LaunchedEffect }
        val m=mass.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val a=area.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if ((mass.isNotBlank() && (m==null || !m.isFinite() || m !in 300.0..10000.0)) || (area.isNotBlank() && (a==null || !a.isFinite() || a !in 0.8..8.0)) || (manual && (linear==null || !linear.isFinite() || linear !in -100.0..100.0))) { status="Check mass, area or manual linear value."; return@LaunchedEffect }
        val w=share.trim().toDoubleOrNull()
        val c=crr.trim().toDoubleOrNull()
        if (tyreMode=="axles" && share.isNotBlank() && (w==null || !w.isFinite() || w !in 0.01..0.99)) { status="Front load fraction must be 0.01–0.99."; return@LaunchedEffect }
        if (tyreMode=="manual" && (c==null || !c.isFinite() || c !in 0.001..0.05)) { status="Crr must be 0.001–0.05."; return@LaunchedEffect }
        delay(650)
        try {
            val result=WService.call(errorHandled = true) { WService.instance().vemApi.getRoadLoadPreview(variant,cd,if(manual) "manual" else "auto",if(manual) linear else null,m,a,
                tyreMode=tyreMode.takeUnless { it=="default" }, tyreGrade=grade.takeIf { tyreMode=="label" },
                tyreFront=front.takeIf { tyreMode=="axles" }, tyreRear=rear.takeIf { tyreMode=="axles" },
                tyreFrontShare=w.takeIf { tyreMode=="axles" }, tyreCrr=c.takeIf { tyreMode=="manual" }, variantId=variantId) }
            currentCoroutineContext().ensureActive()
            if(result is ServiceResult.Success && result.value.schemaVersion==1 && result.value.variant==variant && result.value.points.map { it.speedKph }==(30..150 step 5).toList() && result.value.points.all { pt -> listOf(pt.baselineN,pt.candidateN,pt.baselineKw,pt.candidateKw,pt.baselineKwh100,pt.candidateKwh100).all { it.isFinite() && it >= 0.0 } }) {
                data=result.value;status="${result.value.massKg} kg · ${"%.3f".format(Locale.US,result.value.areaM2)} m² · ${result.value.group}"
            } else status="Road load preview unavailable. Check server version or retry."
        } catch(e: CancellationException){throw e} catch(_: Exception){status="Road load preview unavailable. Retry."}
    }
    HorizontalDivider()
    Text("Road load comparison",style=MaterialTheme.typography.titleMedium)
    Text("Mechanical road load only; not generated VEM or battery consumption.",style=MaterialTheme.typography.bodySmall)
    Text("VEM road load model", style=MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        listOf("default" to "Original (default)", "standard" to "Standard", "v3" to "V3 physics", "v4" to "V4 candidate", "tyre" to "Tyre-adjusted", "epa-measured" to "Measured road load").forEach { (key,label) ->
            FilterChip(selected=roadLoadModel==key,onClick={roadLoadModel=key},enabled=enabled,label={Text(label)})
        }
    }
    Text(if(roadLoadModel=="default") "Original road load unless Automatic profile is selected. Tyre settings are used by Automatic or Tyre-adjusted generation." else "Experimental VEM road load. Standard/tyre set B=0; V3/V4 retain manual B. Explicit density may change C.",style=MaterialTheme.typography.bodySmall)
    if(roadLoadModel=="epa-measured") Text("The server uses measured road load only when compatible; otherwise Original. This comparison shows physics curves.",style=MaterialTheme.typography.bodySmall)
    if(roadLoadModel=="tyre" && tyreMode=="default") Text("Original road load will be used if tyre data is missing.",style=MaterialTheme.typography.bodySmall)
    Text("Tyre-adjusted physics (optional)", style=MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        listOf("default" to "Off", "label" to "EU C1", "axles" to "Front / rear", "manual" to "Manual Crr").forEach { (key,label) ->
            FilterChip(selected=tyreMode==key,onClick={tyreMode=key},enabled=enabled,label={Text(label)})
        }
    }
    if(tyreMode=="label") TyreGradeChips("Efficiency class",grade){grade=it}
    if(tyreMode=="axles") {
        TyreGradeChips("Front class",front){front=it}; TyreGradeChips("Rear class",rear){rear=it}
        OutlinedTextField(value=share,onValueChange={share=it},label={Text("Front load fraction (blank = 0.5)")},singleLine=true)
    }
    if(tyreMode=="manual") OutlinedTextField(value=crr,onValueChange={crr=it},label={Text("Crr (0.001–0.05)")},singleLine=true)
    if(tyreMode=="label" || tyreMode=="axles") Text("C1 label estimates; not measured vehicle road load.",style=MaterialTheme.typography.bodySmall)
    Text(status,style=MaterialTheme.typography.bodySmall)
    val p=data
    if(p==null){TextButton(onClick={retry++}){Text("Retry preview")};return}
    Text(p.areaSource + if(p.manualLinear) " · manual B retained" else "",style=MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Force", "Power", "Energy").forEachIndexed { i,label -> FilterChip(selected=metric==i,onClick={metric=i},label={Text(label)}) }}
    val units = listOf("N", "kW", "kWh/100 km")
    val standard = p.standard?.takeIf { coefficients ->
        listOf(coefficients.a, coefficients.b, coefficients.c).all { it.isFinite() } &&
            p.points.all { point ->
                listOf(point.standardN, point.standardKw, point.standardKwh100).all {
                    it != null && it.isFinite() && it >= 0.0
                }
            }
    }
    val hasStandard = standard != null
    if (!hasStandard) {
        Text("Standard physics unavailable on this server; showing V3 and V4.", style = MaterialTheme.typography.bodySmall)
    }
    val tyre = p.tyre?.takeIf { coeff -> tyreMode!="default" && listOf(coeff.a,coeff.b,coeff.c).all { it.isFinite() } && p.points.all { point -> listOf(point.tyreN,point.tyreKw,point.tyreKwh100).all { it!=null && it.isFinite() && it>=0.0 } } }
    val series = (if (hasStandard) listOf(0, 1, 2) else listOf(1, 2)) + if(tyre!=null) listOf(3) else emptyList()
    if(tyreMode!="default" && tyre==null) Text("Tyre preview unavailable on this server.",style=MaterialTheme.typography.bodySmall)
    if(tyre!=null) p.rollingResistance?.let { rr ->
        Text("Tyre Crr: ${"%.5f".format(Locale.US,rr.crr)} (${if(rr.estimated) "estimated" else "manual"})",style=MaterialTheme.typography.bodySmall)
        if(rr.estimated) Text("Label bounds: ${rr.crrMin?.let { "%.5f".format(Locale.US,it) } ?: "open"} – ${rr.crrMax?.let { "%.5f".format(Locale.US,it) } ?: "open"}",style=MaterialTheme.typography.bodySmall)
    }
    val labels = listOf("Standard physics", "V3 physics", "V4 candidate", "Tyre-adjusted")
    val colors = listOf(Color(0xFFB45309), Color(0xFF64748B), Color(0xFF0D9488), Color(0xFF7C3AED))
    fun value(pt: RoadLoadPoint, index: Int): Double = when (index) {
        0 -> when (metric) { 0 -> pt.standardN; 1 -> pt.standardKw; else -> pt.standardKwh100 } ?: 0.0
        1 -> when (metric) { 0 -> pt.baselineN; 1 -> pt.baselineKw; else -> pt.baselineKwh100 }
        2 -> when (metric) { 0 -> pt.candidateN; 1 -> pt.candidateKw; else -> pt.candidateKwh100 }
        else -> when(metric){0->pt.tyreN;1->pt.tyreKw;else->pt.tyreKwh100} ?: 0.0
    }
    val max = p.points.maxOf { point -> series.maxOf { value(point, it) } }.coerceAtLeast(1.0) * 1.08
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.17f)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        series.forEach { index ->
            Text(labels[index], color = colors[index], style = MaterialTheme.typography.labelMedium)
        }
    }
    if (hasStandard) {
        p.standardCrr?.takeIf { it.isFinite() && it >= 0.0 }?.let {
            Text("Standard Crr: ${"%.4f".format(Locale.US, it)}", style = MaterialTheme.typography.labelSmall)
        }
    }
    Text("0 – ${"%.1f".format(Locale.US, max)} ${units[metric]}", style = MaterialTheme.typography.labelSmall)
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        for (index in series) {
            val path = Path()
            p.points.forEachIndexed { i, point ->
                val x = (point.speedKph - 30) / 120f * size.width
                val y = size.height * (1 - (value(point, index) / max).toFloat())
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val effect = when (index) {
                0 -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
                2 -> PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 4.dp.toPx()))
                3 -> PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(),3.dp.toPx(),2.dp.toPx(),3.dp.toPx()))
                else -> null
            }
            drawPath(path, colors[index], style = Stroke(width = 2.5.dp.toPx(), pathEffect = effect))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("30"); Text("60"); Text("90"); Text("120"); Text("150 km/h")
    }
    val at = p.points.first { it.speedKph == 100 }
    Text("100 km/h", style = MaterialTheme.typography.titleSmall)
    series.forEach { index ->
        Text("${labels[index]}: ${"%.2f".format(Locale.US, value(at, index))} ${units[metric]}", color = colors[index], style = MaterialTheme.typography.bodySmall)
    }
    fun fmt(n: Double) = "%.3f".format(Locale.US, n)
    Text("A / B / C", style = MaterialTheme.typography.labelMedium)
    val coefficients = listOf(standard, p.baseline, p.candidate, tyre)
    series.forEach { index ->
        coefficients[index]?.let { c ->
            Text("${labels[index]}: ${fmt(c.a)} / ${fmt(c.b)} / ${fmt(c.c)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TyreGradeChips(label: String, grade: String, onGrade: (String)->Unit) {
    Text(label,style=MaterialTheme.typography.labelSmall)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        listOf("A","B","C","D","E").forEach { g -> FilterChip(selected=grade==g,onClick={onGrade(g)},label={Text(g)}) }
    }
}
