package com.example.daylens.domain.statistics

import com.example.daylens.data.History
import com.example.daylens.tracking.Interval
import com.example.daylens.tracking.UsageEngine
import java.time.LocalDate
import java.time.ZoneId

data class AppTotal(val pkg: String, val duration: Long, val sessions: Int)

data class Stats(
    val screen: Long, val unlocks: Int, val apps: List<AppTotal>, val hourly: LongArray
)
enum class Period { DAY, WEEK, MONTH }

fun periodStart(day: LocalDate, period: Period): LocalDate = when (period) {
    Period.DAY -> day
    Period.WEEK -> day.minusDays((day.dayOfWeek.value - 1).toLong())
    Period.MONTH -> day.withDayOfMonth(1)
}
fun periodEnd(start: LocalDate, period: Period): LocalDate = when (period) {
    Period.DAY -> start.plusDays(1)
    Period.WEEK -> start.plusWeeks(1)
    Period.MONTH -> start.plusMonths(1)
}
fun statistics(history: History, start: LocalDate, end: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Stats {
    val first = start.toString()
    val last = end.toString()
    val apps = history.apps.filter { it.day >= first && it.day < last }.groupBy { it.packageName }.map { (pkg, rows) ->
        AppTotal(pkg, rows.sumOf { it.end - it.start }, rows.count { it.beginsSession })
    }.sortedByDescending { it.duration }
    val screen = history.screen.filter { it.day >= first && it.day < last }.map { Interval(it.start, it.end) }
    return Stats(
        screen.sumOf { it.duration },
        history.unlocks.count { it.day >= first && it.day < last },
        apps,
        if (end == start.plusDays(1)) UsageEngine.hourlyDurations(screen, start, zone) else LongArray(24)
    )
}
fun dailyScreen(history: History, day: LocalDate): Long =
    history.screen.filter { it.day == day.toString() }.sumOf { it.end - it.start }
