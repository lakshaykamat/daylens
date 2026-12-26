@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.daylens.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
fun AppDetailsScreen(pkg: String, history: History, today: LocalDate, onCategory: (String, String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val label = remember(context, pkg) { AppCatalog.label(context, pkg) }
    val summary = remember(history, pkg, today) { appUsageSummary(history, pkg, today) }
    val peakHour = remember(history, pkg, today) { appPeakHour(history, pkg, today) }
    val category = summary.rule?.category ?: remember(context, pkg) { AppCatalog.category(context, pkg) }
    val sessions = remember(history, pkg) { recordedSessions(history).filter { it.pkg == pkg }.sortedByDescending { it.start } }
    val yesterday = summary.dailyDurations[5]
    val hasYesterday = history.apps.any { it.packageName == pkg && it.day == today.minusDays(1).toString() }
    val hasToday = history.apps.any { it.packageName == pkg && it.day == today.toString() }
    var selected by rememberSaveable(pkg, today.toString()) { mutableStateOf(summary.days.indexOf(today)) }
    var showAll by rememberSaveable(pkg) { mutableStateOf(false) }
    val historyDay = summary.days.getOrNull(selected) ?: today
    val daySessions = remember(sessions, historyDay) { sessionsForDay(sessions, historyDay) }
    var categoryDialog by rememberSaveable(pkg) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        DetailHeader(label, onBack, leadingContent = { AppIcon(pkg, Modifier.size(32.dp)) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = DaylensSpace.Screen).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            InsightCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Metric("Today", if (hasToday) durationText(summary.todayDuration) else "—")
                    Metric("Yesterday", if (hasYesterday) durationText(yesterday) else "—")
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Metric("Sessions", if (hasToday) summary.todaySessions.toString() else "—", Modifier.weight(1f))
                    Metric("Peak", peakHour?.let { peakTimeText(it.hour) } ?: "—", Modifier.weight(1f))
                }
            }
            InsightCard {
                CardTitle("7-Day Usage Trend")
                if (summary.dailyDurations.all { it == 0L }) EmptyMessage("No usage recorded in the last 7 days.")
                else {
                    val recordedDays = remember(history, summary.days) {
                        val days = history.screen.mapTo(mutableSetOf()) { it.day }
                        history.apps.forEach { days.add(it.day) }
                        summary.days.count { it.toString() in days }
                    }
                    val dailyAverage = summary.dailyDurations.sum() / recordedDays.coerceAtLeast(1)
                    UsageChart(summary.dailyDurations,
                        summary.days.map { it.dayOfWeek.name.take(3).lowercase().replaceFirstChar { c -> c.titlecase() } },
                        selected = selected, onSelect = { selected = it; showAll = false }, showValueOnSelect = true,
                        valueLabels = summary.days.map { it.format(DateTimeFormatter.ofPattern("MMM d")) },
                        averageValue = dailyAverage, chartDescription = "7-day usage chart")
                }
            }
            InsightCard {
                CardTitle("Session History")
                Text(if (historyDay == today) "Today" else historyDay.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (daySessions.isEmpty()) EmptyMessage("No sessions recorded for this day.")
                daySessions.take(if (showAll) daySessions.size else 15).forEach { session ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${clockText(session.start)} – ${clockText(session.end)}", Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium)
                        Text(durationText(session.duration), style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (daySessions.size > 15) TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Show less" else "Show more")
                }
            }
            TextButton(onClick = { categoryDialog = true }) { Text("Category: $category · Edit") }
            Spacer(Modifier.height(4.dp))
        }
    }
    if (categoryDialog) ModalBottomSheet(onDismissRequest = { categoryDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)) {
                Text("Category", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                AppCatalog.categories.forEach { item ->
                    Row(Modifier.fillMaxWidth().clickable { onCategory(pkg, item); categoryDialog = false }
                        .height(46.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = category == item, onClick = { onCategory(pkg, item); categoryDialog = false })
                        Spacer(Modifier.width(8.dp))
                        Text(item, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
}
