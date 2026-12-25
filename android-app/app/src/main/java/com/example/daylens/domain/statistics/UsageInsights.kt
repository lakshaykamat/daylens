package com.example.daylens.domain.statistics

import com.example.daylens.data.History
import com.example.daylens.tracking.Interval
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor

data class UsageSession(val pkg: String, val start: Long, val end: Long, val beginsSession: Boolean) {
    val duration: Long get() = end - start
}

/** Join midnight continuations without counting them as new sessions. */
fun recordedSessions(history: History): List<UsageSession> {
    val result = mutableListOf<UsageSession>()
    for (row in history.apps.sortedBy { it.start }) {
        val previous = result.lastOrNull()
        if (!row.beginsSession && previous?.pkg == row.packageName && previous.end == row.start) {
            result[result.lastIndex] = previous.copy(end = row.end)
        } else {
            result.add(UsageSession(row.packageName, row.start, row.end, row.beginsSession))
        }
    }
    return result
}

fun sessionsStartingOn(history: History, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<UsageSession> =
    recordedSessions(history).filter { it.beginsSession && Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() == day }

/** Report gaps bounded by recorded screen intervals or the last successful sync. */
fun screenFreeWindows(
    history: History, day: LocalDate, observedUntil: Long, zone: ZoneId = ZoneId.systemDefault()
): List<Interval> {
    val rows = history.screen.filter { it.day == day.toString() }.sortedBy { it.start }
    if (rows.isEmpty()) return emptyList()
    val gaps = mutableListOf<Interval>()
    var end = rows.first().end
    for (row in rows.drop(1)) {
        if (row.start > end) gaps.add(Interval(end, row.start))
        end = maxOf(end, row.end)
    }
    val observedDay = Instant.ofEpochMilli(observedUntil).atZone(zone).toLocalDate()
    if (day == observedDay && observedUntil > end) gaps.add(Interval(end, observedUntil))
    return gaps
}

/** Round category shares to whole percentages while keeping their sum at 100. */
fun categoryPercentages(durations: List<Long>): List<Int> {
    val total = durations.sumOf { it.coerceAtLeast(0L).toDouble() }
    if (total == 0.0) return List(durations.size) { 0 }
    val shares = durations.map { it.coerceAtLeast(0L).toDouble() * 100 / total }
    val percentages = shares.map { floor(it).toInt() }.toMutableList()
    val remaining = (100 - percentages.sum()).coerceAtLeast(0)
    val byRemainder = shares.indices.sortedWith(
        compareByDescending<Int> { shares[it] - percentages[it] }.thenBy { it }
    )
    byRemainder.take(remaining).forEach { percentages[it]++ }
    return percentages
}
