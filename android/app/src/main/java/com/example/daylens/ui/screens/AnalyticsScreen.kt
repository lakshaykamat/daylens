package com.example.daylens.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.daylens.data.History
import com.example.daylens.domain.statistics.*
import com.example.daylens.tracking.AppCatalog
import com.example.daylens.ui.components.*
import com.example.daylens.ui.format.*
import com.example.daylens.ui.theme.DaylensSpace
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun AnalyticsScreen(history: History, today: LocalDate, onApp: (String) -> Unit, onSettings: () -> Unit) {
    var monthly by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf(today.toString()) }
    val period = if (monthly) Period.MONTH else Period.WEEK
    val start = periodStart(LocalDate.parse(anchor), period)
    val end = minOf(periodEnd(start, period), today.plusDays(1))
    fun shift(direction: Long) = if (monthly) start.plusMonths(direction) else start.plusWeeks(direction)
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Analytics", onSettings)
        Column(Modifier.fillMaxSize().padding(horizontal = DaylensSpace.Screen)) {
            SegmentTabs(listOf("Week", "Month"), if (monthly) 1 else 0) {
                monthly = it == 1
                anchor = today.toString()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = shift(-1).toString() }) { GlyphIcon(Glyph.LEFT) }
                Text(displayPeriodLabel(start, period), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                IconButton(onClick = { anchor = shift(1).toString() },
                    enabled = shift(1) <= periodStart(today, period)) { GlyphIcon(Glyph.RIGHT) }
            }
            AnalyticsContent(history, start, end, period, onApp)
        }
    }
}

private fun displayPeriodLabel(start: LocalDate, period: Period): String {
    val fmt = DateTimeFormatter.ofPattern("MMM d")
    return when (period) {
        Period.DAY -> start.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
        Period.WEEK -> if (start.year != start.plusDays(6).year)
            "${start.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))} – ${start.plusDays(6).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}"
            else "${start.format(fmt)} – ${start.plusDays(6).format(fmt)} · ${start.year}"
        Period.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    }
}

private fun dailyTotals(history: History, start: LocalDate, end: LocalDate): List<Pair<LocalDate, Long?>> {
    val totals = history.screen.filter { it.day >= start.toString() && it.day < end.toString() }
        .groupBy { it.day }.mapValues { (_, rows) -> rows.sumOf { it.end - it.start } }
    return generateSequence(start) { it.plusDays(1) }.takeWhile { it < end }
        .map { it to totals[it.toString()] }.toList()
}

@Composable
private fun AnalyticsContent(history: History, start: LocalDate, end: LocalDate, period: Period,
    onApp: (String) -> Unit) {
    val stats = remember(history, start, end) { statistics(history, start, end) }
    val daily = remember(history, start, period) { dailyTotals(history, start, periodEnd(start, period)) }
    val recorded = daily.mapNotNull { (day, duration) -> duration?.let { day to it } }
    val dailyAverage = recorded.takeIf { it.isNotEmpty() }?.let { it.sumOf { day -> day.second } / it.size }
    val peak = remember(history, start, end) { peakUsageHour(screenHourlyTotals(history, start, end)) }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        InsightCard {
            Row(Modifier.fillMaxWidth()) {
                Metric("Avg screen time", dailyAverage?.let(::durationText) ?: "—", Modifier.weight(1f))
                Metric("Peak", peak?.let { peakTimeText(it.hour) } ?: "—", Modifier.weight(1f))
            }
        }
        InsightCard {
            CardTitle("Daily Usage Trend")
            if (daily.none { it.second != null }) EmptyMessage("No screen time recorded for this period.")
            else {
                var selected by rememberSaveable(start.toString()) { mutableStateOf<Int?>(null) }
                val labels = daily.map { if (period == Period.WEEK) it.first.dayOfWeek.name.take(3).lowercase().replaceFirstChar(Char::titlecase)
                    else if (it.first.dayOfMonth % 7 == 1) it.first.dayOfMonth.toString() else "" }
                UsageChart(daily.map { it.second ?: 0L }.toLongArray(), labels,
                    selected = selected, onSelect = { selected = it }, showValueOnSelect = true,
                    selectedValueLabel = selected?.takeIf { it in daily.indices }?.let {
                        daily[it].second?.let(::durationText) ?: "No record"
                    }, averageValue = dailyAverage)
            }
        }
        val weekdays = recorded.filter { it.first.dayOfWeek.value <= 5 }
        val weekends = recorded.filter { it.first.dayOfWeek.value > 5 }
        val weekdayAverage = weekdays.takeIf { it.isNotEmpty() }?.let { it.sumOf { day -> day.second } / it.size }
        val weekendAverage = weekends.takeIf { it.isNotEmpty() }?.let { it.sumOf { day -> day.second } / it.size }
        val maximum = maxOf(weekdayAverage ?: 0L, weekendAverage ?: 0L, 1L)
        InsightCard {
            CardTitle("Weekday vs Weekend")
            UsageAverageBar("Weekday", weekdayAverage, maximum, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            UsageAverageBar("Weekend", weekendAverage, maximum, MaterialTheme.colorScheme.secondary)
        }
        val categories = remember(stats.apps, history.rules, context) {
            categoryTotals(stats.apps, history.rules) { AppCatalog.category(context, it) }
        }
        InsightCard {
            CardTitle("Category Breakdown")
            if (categories.isEmpty()) EmptyMessage("No app usage yet.")
            else CategoryBreakdown(categories)
        }
        if (stats.apps.isNotEmpty()) InsightCard {
            CardTitle("Most Used")
            val max = stats.apps.first().duration
            stats.apps.take(5).forEach { AppRow(it, { onApp(it.pkg) }, max) }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun UsageAverageBar(label: String, average: Long?, maximum: Long, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(average?.let(::durationText) ?: "—", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { ((average ?: 0L).toFloat() / maximum).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant
    )
}
