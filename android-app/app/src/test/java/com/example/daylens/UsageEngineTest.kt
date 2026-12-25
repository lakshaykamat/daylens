package com.example.daylens

import com.example.daylens.tracking.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class UsageEngineTest {
    private fun e(time: Long, kind: EventKind, app: String = "", activity: String = "") =
        TrackEvent(time, kind, app, activity)

    @Test fun screenTimeAndForegroundAreIndependent() {
        val result = UsageEngine.calculate(listOf(
            e(10, EventKind.SCREEN_ON), e(15, EventKind.UNLOCK),
            e(20, EventKind.RESUME, "a"), e(40, EventKind.PAUSE, "a"),
            e(50, EventKind.LOCK), e(70, EventKind.SCREEN_OFF)
        ), 0, 100)
        assertEquals(listOf(Interval(10,70)), result.screen)
        assertEquals(listOf(AppInterval("a",20,40)), result.apps)
        assertEquals(listOf(15L), result.unlocks)
    }

    @Test fun duplicateAndAdjacentActivitiesDoNotCreateExtraSessions() {
        val result = UsageEngine.calculate(listOf(
            e(10, EventKind.RESUME, "a", "one"), e(11, EventKind.RESUME, "a", "one"),
            e(20, EventKind.RESUME, "a", "two"), e(21, EventKind.PAUSE, "a", "one"),
            e(30, EventKind.PAUSE, "a", "two"), e(31, EventKind.RESUME, "a", "three"),
            e(50, EventKind.PAUSE, "a", "three"), e(51, EventKind.PAUSE, "a", "three")
        ), 0, 100)
        assertEquals(listOf(AppInterval("a",10,50)), result.apps)
    }

    @Test fun switchingAppsAndLockBreakSessions() {
        val result = UsageEngine.calculate(listOf(
            e(10, EventKind.RESUME, "a"), e(20, EventKind.PAUSE, "a"),
            e(21, EventKind.RESUME, "b"), e(30, EventKind.PAUSE, "b"),
            e(31, EventKind.RESUME, "a"), e(40, EventKind.LOCK),
            e(41, EventKind.UNLOCK), e(42, EventKind.UNLOCK),
            e(43, EventKind.RESUME, "a"), e(50, EventKind.SCREEN_OFF)
        ), 0, 100)
        assertEquals(listOf(AppInterval("a",10,20), AppInterval("b",21,30),
            AppInterval("a",31,40), AppInterval("a",43,50)), result.apps)
        assertEquals(listOf(41L), result.unlocks)
    }

    @Test fun startupDoesNotBridgePoweredOffTime() {
        val result = UsageEngine.calculate(listOf(
            e(10, EventKind.SCREEN_ON), e(12, EventKind.RESUME, "a"),
            e(20, EventKind.PAUSE, "a"), e(1000, EventKind.STARTUP),
            e(1010, EventKind.SCREEN_ON), e(1020, EventKind.RESUME, "b"),
            e(1030, EventKind.SHUTDOWN)
        ), 0, 2000)
        assertEquals(listOf(AppInterval("a",12,20), AppInterval("b",1020,1030)), result.apps)
        assertEquals(listOf(Interval(10,20), Interval(1010,1030)), result.screen)
    }

    @Test fun lookbackPreservesOriginalStartAndClipsScreen() {
        val result = UsageEngine.calculate(listOf(
            e(10, EventKind.SCREEN_ON), e(20, EventKind.RESUME, "a"),
            e(80, EventKind.PAUSE, "a"), e(90, EventKind.SCREEN_OFF)
        ), 50, 100)
        assertEquals(listOf(AppInterval("a",20,80)), result.apps)
        assertEquals(listOf(Interval(50,90)), result.screen)
    }

    @Test fun midnightSplitsWithoutDoubleCountingSession() {
        val zone = ZoneId.of("Asia/Kolkata")
        val midnight = LocalDate.of(2026, 12, 25).atStartOfDay(zone).toInstant().toEpochMilli()
        val slices = UsageEngine.splitDays(midnight - 60_000, midnight + 60_000, zone, true)
        assertEquals(2, slices.size)
        assertTrue(slices[0].beginsSession)
        assertFalse(slices[1].beginsSession)
        assertEquals(LocalDate.of(2026, 12, 25), slices[1].day)
        assertEquals(120_000L, slices.sumOf { it.end - it.start })
    }

    @Test fun daylightSavingRepeatedAndMissingHours() {
        val zone = ZoneId.of("America/New_York")
        for ((date, hours) in listOf(LocalDate.of(2026, 3, 8) to 23, LocalDate.of(2026, 11, 1) to 25)) {
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val bins = UsageEngine.hourlyDurations(listOf(Interval(start,end)), date, zone)
            assertEquals(hours * 3_600_000L, bins.sum())
            assertEquals(if (hours == 23) 0L else 7_200_000L, bins[1 + if (hours == 23) 1 else 0])
        }
    }
}
