package com.example.daylens.tracking

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Android-independent event stream. Times are epoch milliseconds. */
enum class EventKind { RESUME, PAUSE, SCREEN_ON, SCREEN_OFF, LOCK, UNLOCK, SHUTDOWN, STARTUP }
data class TrackEvent(val time: Long, val kind: EventKind, val app: String = "", val activity: String = "")
data class Interval(val start: Long, val end: Long) {
    val duration: Long get() = (end - start).coerceAtLeast(0)
}
data class AppInterval(val app: String, val start: Long, val end: Long)
data class UsageResult(val apps: List<AppInterval>, val screen: List<Interval>, val unlocks: List<Long>)
data class DaySlice(val day: LocalDate, val start: Long, val end: Long, val beginsSession: Boolean)

object UsageEngine {
    private const val HANDOFF_MS = 1_000L

    /**
     * Reconstruct one foreground app at a time. Earlier events establish state at the
     * window boundary. Adjacent activities in the same app form one session.
     */
    fun calculate(events: List<TrackEvent>, from: Long, until: Long): UsageResult {
        require(until >= from)
        val apps = mutableListOf<AppInterval>()
        val screen = mutableListOf<Interval>()
        val unlocks = mutableListOf<Long>()
        var app: String? = null
        var activity = ""
        var appStart = 0L
        var screenStart: Long? = null
        var locked: Boolean? = null
        var canMerge = false
        var lastTime: Long? = null

        fun closeApp(time: Long) {
            val name = app ?: return
            if (time > appStart) apps.add(AppInterval(name, appStart, time))
            app = null
            activity = ""
        }
        fun closeScreen(time: Long) {
            val start = screenStart ?: return
            if (time > start) screen.add(Interval(start, time))
            screenStart = null
        }
        events.asSequence().filter { it.time < until }.sortedBy { it.time }.forEach { e ->
            when (e.kind) {
                EventKind.RESUME -> if (e.app.isNotBlank()) {
                    if (app != e.app) {
                        if (app != null) {
                            closeApp(e.time)
                            canMerge = false
                        }
                        val previous = apps.lastOrNull()
                        val merge = canMerge && previous?.app == e.app &&
                            e.time - previous.end in 0..HANDOFF_MS
                        appStart = if (merge) apps.removeAt(apps.lastIndex).start else e.time
                        app = e.app
                    }
                    activity = e.activity
                    canMerge = false
                }
                EventKind.PAUSE -> if (app == e.app &&
                    (activity.isEmpty() || e.activity.isEmpty() || activity == e.activity)) {
                    closeApp(e.time)
                    canMerge = true
                }
                EventKind.SCREEN_ON -> if (screenStart == null) screenStart = e.time
                EventKind.SCREEN_OFF -> {
                    closeApp(e.time)
                    closeScreen(e.time)
                    canMerge = false
                }
                EventKind.LOCK -> {
                    locked = true
                    closeApp(e.time)
                    canMerge = false
                }
                EventKind.UNLOCK -> {
                    if (locked != false && e.time >= from) unlocks.add(e.time)
                    locked = false
                }
                EventKind.SHUTDOWN, EventKind.STARTUP -> {
                    // A startup without a shutdown must not bridge the powered-off gap.
                    val end = if (e.kind == EventKind.STARTUP) lastTime ?: e.time else e.time
                    closeApp(end)
                    closeScreen(end)
                    locked = null
                    canMerge = false
                }
            }
            lastTime = e.time
        }
        closeApp(until)
        closeScreen(until)
        // Keep original app starts so midnight continuations are not counted twice.
        return UsageResult(
            apps.filter { it.end > from && it.start < until },
            screen.map { Interval(maxOf(from, it.start), minOf(until, it.end)) }
                .filter { it.duration > 0 },
            unlocks
        )
    }

    fun splitDays(start: Long, end: Long, zone: ZoneId, sessionStart: Boolean): List<DaySlice> {
        if (end <= start) return emptyList()
        val result = mutableListOf<DaySlice>()
        var cursor = start
        while (cursor < end) {
            val day = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val next = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val stop = minOf(next, end)
            result.add(DaySlice(day, cursor, stop, sessionStart && cursor == start))
            cursor = stop
        }
        return result
    }

    fun hourlyDurations(intervals: List<Interval>, day: LocalDate, zone: ZoneId): LongArray {
        val result = LongArray(24)
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        for (interval in intervals) {
            var cursor = maxOf(dayStart, interval.start)
            val end = minOf(dayEnd, interval.end)
            while (cursor < end) {
                val zoned = Instant.ofEpochMilli(cursor).atZone(zone)
                // Zoned arithmetic handles repeated and skipped hours at DST transitions.
                val boundary = zoned.withMinute(0).withSecond(0).withNano(0).plusHours(1)
                    .toInstant().toEpochMilli()
                val stop = minOf(end, boundary)
                result[zoned.hour] += stop - cursor
                cursor = stop
            }
        }
        return result
    }
}
