package com.example.daylens.domain.statistics

import com.example.daylens.data.AppRule
import com.example.daylens.data.AppUsage
import com.example.daylens.data.History
import com.example.daylens.tracking.Interval
import com.example.daylens.tracking.UsageEngine
import java.time.LocalDate
import java.time.ZoneId

fun appPeakHour(history: History, pkg: String, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): PeakHour? {
    val intervals = history.apps.asSequence()
        .filter { it.packageName == pkg && it.day == day.toString() }
        .map { Interval(it.start, it.end) }.toList()
    return peakUsageHour(UsageEngine.hourlyDurations(intervals, day, zone))
}

data class AppUsageSummary(
    val rule: AppRule?,
    val todayDuration: Long,
    val todaySessions: Int,
    val days: List<LocalDate>,
    val dailyDurations: LongArray,
    val sessions: List<AppUsage>
)

fun appUsageSummary(history: History, pkg: String, today: LocalDate): AppUsageSummary {
    val sessions = history.apps.filter { it.packageName == pkg }
    val todaySessions = sessions.filter { it.day == today.toString() }
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    return AppUsageSummary(
        rule = history.rules.find { it.packageName == pkg },
        todayDuration = todaySessions.sumOf { it.end - it.start },
        todaySessions = todaySessions.count { it.beginsSession },
        days = days,
        dailyDurations = days.map { day ->
            sessions.filter { it.day == day.toString() }.sumOf { it.end - it.start }
        }.toLongArray(),
        sessions = sessions.sortedByDescending { it.start }
    )
}

fun categoryTotals(
    apps: List<AppTotal>,
    rules: List<AppRule>,
    defaultCategory: (String) -> String
): List<Pair<String, Long>> {
    val rulesByPackage = rules.associateBy { it.packageName }
    return apps.groupBy { rulesByPackage[it.pkg]?.category ?: defaultCategory(it.pkg) }
        .mapValues { (_, categoryApps) -> categoryApps.sumOf { it.duration } }
        .entries.sortedByDescending { it.value }
        .map { it.key to it.value }
}
