package com.example.daylens.ui.screens

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.daylens.data.History
import com.example.daylens.domain.statistics.*
import com.example.daylens.ui.components.*
import com.example.daylens.ui.format.*
import com.example.daylens.ui.util.openSettings
import com.example.daylens.ui.theme.DaylensSpace
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun UsageLoading() {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text("Loading usage...", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun HomeScreen(
    history: History, today: LocalDate, observedUntil: Long, access: Boolean, syncError: Boolean,
    onApp: (String) -> Unit, onAll: () -> Unit, loading: Boolean = false
) {
    val stats = remember(history, today) { statistics(history, today, today.plusDays(1)) }
    val sessions = remember(history, today) { sessionsStartingOn(history, today) }
    val gaps = remember(history, today, observedUntil) { screenFreeWindows(history, today, observedUntil) }
    val hasToday = history.screen.any { it.day == today.toString() }
    val hasYesterday = history.screen.any { it.day == today.minusDays(1).toString() }
    val difference = stats.screen - dailyScreen(history, today.minusDays(1))
    val comparison = when {
        !hasToday || !hasYesterday -> null
        difference == 0L -> "Same as yesterday"
        difference > 0 -> "+${durationText(difference)} vs yesterday"
        else -> "−${durationText(-difference)} vs yesterday"
    }
    var hour by rememberSaveable { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    if (loading && access && history.screen.isEmpty() && history.apps.isEmpty()) {
        UsageLoading()
        return
    }
    if (!access && history.screen.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphIcon(Glyph.SHIELD, Modifier.size(60.dp), MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(18.dp))
                Text("Usage Access Required", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Daylens needs Usage Access permission to measure active app screen time.",
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(24.dp))
                Button(onClick = { openSettings(context, AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS) },
                    modifier = Modifier.fillMaxWidth()) { Text("Open Android Settings") }
            }
        }
        return
    }
    if (access && history.screen.isEmpty() && history.apps.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphIcon(Glyph.CLOCK, Modifier.size(60.dp), MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(18.dp))
                Text("No Data Available Yet", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Daylens is ready. Screen-time tracking begins as soon as you use your device.",
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                    Text("Usage statistics will appear after a few hours of device activity.",
                        Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = DaylensSpace.Screen).padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!access) TextButton(onClick = { openSettings(context, AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS) }) {
            Text("Usage access is off. Reconnect")
        }
        if (syncError) EmptyMessage("Usage could not be refreshed. Daylens will retry while open.")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            BoxWithConstraints(Modifier.padding(20.dp)) {
                val fontScale = LocalDensity.current.fontScale
                val compactType = maxWidth < 340.dp
                val value: @Composable () -> Unit = {
                    Column {
                        Text(if (hasToday) durationText(stats.screen) else "—",
                            style = if (compactType) MaterialTheme.typography.displaySmall
                                else MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary)
                        if (comparison != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(comparison, style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (maxWidth >= 260.dp && fontScale <= 1.3f) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { value() }
                        Spacer(Modifier.width(8.dp))
                        HomeUsageIllustration(stats.screen, Modifier.size(96.dp))
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        HomeUsageIllustration(stats.screen, Modifier.align(Alignment.End).size(80.dp))
                        value()
                    }
                }
            }
        }
        MetricStrip(listOf(
            "Unlocks" to (if (hasToday || stats.unlocks > 0) stats.unlocks.toString() else "—"),
            "Sessions" to (if (hasToday || sessions.isNotEmpty()) sessions.size.toString() else "—"),
            "Peak" to (peakUsageHour(stats.hourly)?.let { peakTimeText(it.hour) } ?: "—")
        ))
        InsightCard {
            CardTitle("Hourly activity")
            if (hasToday) {
                val observedHour = Instant.ofEpochMilli(observedUntil).atZone(ZoneId.systemDefault())
                val elapsedHours = if (observedHour.toLocalDate() == today) observedHour.hour + 1 else 24
                val hourlyAverage = stats.hourly.take(elapsedHours).sum() / elapsedHours
                UsageChart(stats.hourly, listOf(0, 6, 12, 18).map(::hourLabel),
                    selected = hour, onSelect = { hour = it }, showValueOnSelect = true,
                    averageValue = hourlyAverage, averageLabel = "Hourly average",
                    labelPositions = listOf(0, 6, 12, 18), valueLabels = stats.hourly.indices.map(::hourLabel),
                    chartDescription = "Hourly activity chart")
            } else EmptyMessage("Hourly activity will appear after usage is recorded.")
        }
        val longest = gaps.maxByOrNull { it.duration }
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.CLOCK, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(7.dp))
                Text(longest?.let { "${durationText(it.duration)} screen-free period (${clockText(it.start)} – ${clockText(it.end)})" }
                    ?: "No recorded screen-free period yet", style = MaterialTheme.typography.bodyMedium)
            }
        }
        InsightCard {
            CardTitle("Most used apps")
            if (stats.apps.isEmpty()) EmptyMessage("App usage will appear as you use your phone.")
            val max = stats.apps.firstOrNull()?.duration ?: 1
            stats.apps.take(5).forEach { AppRow(it, { onApp(it.pkg) }, max) }
            TextButton(onClick = onAll, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("View all apps") }
        }
    }
}
