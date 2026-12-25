package com.example.daylens.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.daylens.ui.format.durationText
import com.example.daylens.ui.format.hourlyScale
import com.example.daylens.domain.statistics.categoryPercentages
import com.example.daylens.ui.theme.Clay
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

@Composable
fun ActivityChart(values: LongArray, selected: Int?, onSelect: (Int) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.primaryContainer
    val grid = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val peak = values.maxOrNull() ?: 0L
    val scale = if (peak < 15 * 60_000L) max(60_000L, peak) else hourlyScale(values)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(500)) }
    Column {
        Canvas(Modifier.fillMaxWidth().height(96.dp)
            .semantics {
                contentDescription = "Hourly activity chart"
                customActions = values.indices.map { index ->
                    CustomAccessibilityAction("Hour $index, ${durationText(values[index])}") {
                        onSelect(index)
                        true
                    }
                }
            }.pointerInput(values.size) {
                detectTapGestures { pos ->
                    if (values.isNotEmpty()) onSelect((pos.x / size.width * values.size).toInt().coerceIn(values.indices))
                }
            }) {
            for (i in 0..3) {
                val y = size.height * i / 3
                drawLine(grid.copy(alpha = .7f), Offset(0f, y), Offset(size.width, y), 1f)
            }
            if (values.isNotEmpty()) {
                val slot = size.width / values.size
                val width = slot * .78f
                values.forEachIndexed { index, value ->
                    if (value > 0) {
                        val height = size.height * (value.toFloat() / scale).coerceIn(0f, 1f) * progress.value
                        drawRoundRect(if (selected == index) accent else primary,
                            Offset(index * slot + (slot - width) / 2, size.height - height),
                            Size(width, height), CornerRadius(4.dp.toPx()))
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth()) {
            // Each label marks the start of a six-hour interval on the 24-hour chart.
            listOf("12 AM", "6 AM", "12 PM", "6 PM").forEach {
                Box(Modifier.weight(1f)) {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = muted)
                }
            }
        }
    }
}

@Composable
fun UsageChart(
    values: LongArray,
    labels: List<String>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    onSelect: (Int) -> Unit = {},
    fixedMax: Long? = null,
    showValueOnSelect: Boolean = false,
    selectedValueLabel: String? = null,
    averageValue: Long? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val averageColor = MaterialTheme.colorScheme.secondary
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(450)) }
    val maxValue = (fixedMax ?: max(60_000L, values.maxOrNull() ?: 0L)).coerceAtLeast(1L)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val tooltipStyle = MaterialTheme.typography.labelMedium
    val selectedIndex = selected?.takeIf { it in values.indices }
    val tooltipText = selectedIndex?.let { selectedValueLabel ?: durationText(values[it]) }
    val tooltipSize = textMeasurer.measure(tooltipText ?: "00h 00m", style = tooltipStyle).size
    val tooltipHeight = with(density) { tooltipSize.height.toDp() } + 6.dp
    val headroom = if (showValueOnSelect) tooltipHeight + 4.dp else 0.dp
    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(104.dp + headroom)) {
        Canvas(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(104.dp)
            .semantics {
                contentDescription = "Usage chart"
                customActions = values.indices.map { index ->
                    CustomAccessibilityAction("Bar ${index + 1}, ${durationText(values[index])}") {
                        onSelect(index)
                        true
                    }
                }
            }
            .pointerInput(values.size) {
                detectTapGestures { pos ->
                    if (values.isNotEmpty()) onSelect((pos.x / size.width * values.size).toInt().coerceIn(values.indices))
                }
            }) {
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1f)
            if (values.isNotEmpty()) {
                val slot = size.width / values.size
                val width = slot * if (values.size > 16) .66f else .60f
                values.forEachIndexed { index, value ->
                    val height = max(2.dp.toPx(), size.height * (value.toFloat() / maxValue).coerceIn(0f,1f) * progress.value)
                    val color = when {
                        selected == index -> primary
                        value > 0 -> primary.copy(alpha = if (selectedIndex != null) .55f else 1f)
                        else -> muted.copy(alpha = .20f)
                    }
                    drawRoundRect(color, Offset(slot * index + (slot-width)/2, size.height-height),
                        Size(width,height), CornerRadius(4.dp.toPx()))
                }
            }
            if (averageValue != null) {
                val y = size.height * (1f - (averageValue.toFloat() / maxValue).coerceIn(0f, 1f))
                drawLine(averageColor, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(),
                    cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
            }
        }
        if (showValueOnSelect && selectedIndex != null && tooltipText != null) {
            val chartWidth = with(density) { maxWidth.toPx() }
            val chartHeight = with(density) { 104.dp.toPx() }
            val paddingX = with(density) { 8.dp.toPx() }
            val gap = with(density) { 4.dp.toPx() }
            val labelWidth = tooltipSize.width + paddingX * 2
            val barHeight = max(with(density) { 2.dp.toPx() },
                chartHeight * (values[selectedIndex].toFloat() / maxValue).coerceIn(0f, 1f) * progress.value)
            val x = ((selectedIndex + .5f) * chartWidth / values.size - labelWidth / 2)
                .coerceIn(0f, (chartWidth - labelWidth).coerceAtLeast(0f))
            val y = (with(density) { (104.dp + headroom).toPx() } - barHeight - gap -
                with(density) { tooltipHeight.toPx() }).coerceAtLeast(0f)
            Surface(
                modifier = Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(tooltipText, Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = tooltipStyle, maxLines = 1)
            }
        }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, style = MaterialTheme.typography.labelMedium, color = muted) }
        }
        if (averageValue != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(width = 24.dp, height = 8.dp)) {
                    drawLine(averageColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                        2.dp.toPx(), cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                }
                Spacer(Modifier.width(8.dp))
                Text("Daily average · ${durationText(averageValue)}", style = MaterialTheme.typography.labelMedium, color = muted)
            }
        }
    }
}

@Composable
fun CategoryBreakdown(categories: List<Pair<String, Long>>) {
    val colors = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary,
        Color(0xFFC9C5B6), Color(0xFF9EA5C1), Color(0xFFAD904E),
        Color(0xFF9D6981), Color(0xFF719875), MaterialTheme.colorScheme.outline,
        Color(0xFF777AA4)
    )
    val total = categories.sumOf { it.second }.coerceAtLeast(1L)
    val percentages = categoryPercentages(categories.map { it.second })
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 440.dp
        val chart: @Composable () -> Unit = {
            Canvas(Modifier.size(152.dp).semantics { contentDescription = "Category breakdown" }) {
                val stroke = 36.dp.toPx()
                var angle = -90f
                categories.forEachIndexed { index, (_, duration) ->
                    val sweep = duration.toFloat() / total * 360f
                    val sliceColor = colors[index % colors.size]
                    drawArc(sliceColor, angle, sweep, false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke))
                    val percent = percentages[index]
                    if (percent > 0 && sweep >= 35f) {
                        val ink = if (sliceColor.luminance() > .20f) Color(0xFF1B1E1A) else Color.White
                        val label = textMeasurer.measure("$percent%", style = labelStyle.copy(color = ink))
                        val radius = (size.width - stroke) / 2
                        val arcLength = radius * sweep * PI.toFloat() / 180f
                        if (arcLength >= label.size.width + 4.dp.toPx()) {
                            val radians = (angle + sweep / 2) * PI.toFloat() / 180f
                            val center = Offset(size.width / 2 + cos(radians) * radius,
                                size.height / 2 + sin(radians) * radius)
                            drawText(label, topLeft = Offset(center.x - label.size.width / 2f,
                                center.y - label.size.height / 2f))
                        }
                    }
                    angle += sweep
                }
            }
        }
        val legend: @Composable () -> Unit = {
            Column {
                categories.forEachIndexed { index, (name, duration) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(colors[index % colors.size]))
                        Spacer(Modifier.width(8.dp))
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(8.dp))
                        Text(durationText(duration), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text("${percentages[index]}%", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (compact) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                chart()
                Spacer(Modifier.height(12.dp))
                legend()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                chart()
                Spacer(Modifier.width(20.dp))
                Box(Modifier.weight(1f)) { legend() }
            }
        }
    }
}

@Composable
fun CategoryDonut(categories: List<Pair<String, Long>>, modifier: Modifier = Modifier) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary,
        Color(0xFFC9C5B6), Color(0xFF9EA5C1), Color(0xFFAD904E))
    val total = categories.sumOf { it.second }.coerceAtLeast(1L)
    Canvas(modifier.size(86.dp).semantics { contentDescription = "Category breakdown" }) {
        val stroke = 17.dp.toPx()
        var angle = -90f
        categories.forEachIndexed { index, (_, duration) ->
            val sweep = duration.toFloat() / total * 360f
            drawArc(colors[index % colors.size], angle, sweep, false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
            angle += sweep
        }
    }
}
