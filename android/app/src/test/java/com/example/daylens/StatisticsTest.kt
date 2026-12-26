package com.example.daylens

import com.example.daylens.data.*
import com.example.daylens.domain.statistics.*
import com.example.daylens.ui.format.durationText
import com.example.daylens.ui.format.clockText
import com.example.daylens.ui.format.hourLabel
import com.example.daylens.ui.format.peakTimeText
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatisticsTest {
    @Test fun totalsUseScreenIntervalsAndCountOnlySessionStarts() {
        val day = LocalDate.of(2026, 12, 24)
        val midnight = day.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val history = History(
            apps = listOf(AppUsage(day.toString(),"a",10,30,true),
                AppUsage(day.toString(),"a",40,50,false), AppUsage(day.toString(),"b",60,80,true)),
            screen = listOf(ScreenUsage(day.toString(),midnight,midnight + 100)),
            unlocks = listOf(Unlock(5,day.toString()), Unlock(6,day.minusDays(1).toString()))
        )
        val stats = statistics(history, day, day.plusDays(1), ZoneId.of("UTC"))
        assertEquals(100L, stats.screen)
        assertEquals(1, stats.unlocks)
        assertEquals(AppTotal("a",30,1), stats.apps.first())
        assertEquals(100L, stats.hourly.sum())
    }

    @Test fun periodsUseCalendarBoundaries() {
        val day = LocalDate.of(2026, 12, 24)
        assertEquals(LocalDate.of(2026, 12, 21), periodStart(day, Period.WEEK))
        assertEquals(LocalDate.of(2026, 12, 1), periodStart(day, Period.MONTH))
        assertEquals(LocalDate.of(2027, 1, 1), periodEnd(periodStart(day, Period.MONTH), Period.MONTH))
    }

    @Test fun durationFormatting() {
        assertEquals("0m", durationText(0))
        assertEquals("<1m", durationText(999))
        assertEquals("2h 5m", durationText(7_500_000))
    }

    @Test fun sessionTimesUse24HourFormat() {
        val day = LocalDate.of(2026, 12, 24)
        fun timestamp(hour: Int, minute: Int) = day.atTime(hour, minute)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("00:05", clockText(timestamp(0, 5)))
        assertEquals("14:30", clockText(timestamp(14, 30)))
        assertEquals("23:59", clockText(timestamp(23, 59)))
        assertEquals("00:00", hourLabel(0))
        assertEquals("18:00", hourLabel(18))
        assertEquals("12–13", peakTimeText(12))
        assertEquals("00–01", peakTimeText(0))
        assertEquals("11–12", peakTimeText(11))
        assertEquals("23–00", peakTimeText(23))
    }

    @Test fun appPeakHourUsesOnlyTheRequestedAppAndDay() {
        val day = LocalDate.of(2026, 12, 24)
        val zone = ZoneId.of("UTC")
        fun at(hour: Int, minute: Int) = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        val history = History(apps = listOf(
            AppUsage(day.toString(), "a", at(10, 45), at(11, 20), true),
            AppUsage(day.toString(), "a", at(11, 30), at(11, 50), true),
            AppUsage(day.toString(), "b", at(12, 0), at(13, 0), true)
        ))
        assertEquals(PeakHour(11, 40 * 60_000L), appPeakHour(history, "a", day, zone))
        assertNull(appPeakHour(history, "a", day.minusDays(1), zone))
    }

    @Test fun periodPeakCombinesScreenTimeAtTheSameHourAcrossDays() {
        val day = LocalDate.of(2026, 12, 24)
        val zone = ZoneId.of("UTC")
        fun record(date: LocalDate, hour: Int, minutes: Long): ScreenUsage {
            val start = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
            return ScreenUsage(date.toString(), start, start + minutes * 60_000)
        }
        val history = History(screen = listOf(
            record(day, 9, 35), record(day, 12, 50), record(day.plusDays(1), 9, 40),
            record(day.plusDays(2), 14, 60)
        ))
        val hourly = screenHourlyTotals(history, day, day.plusDays(2), zone)
        assertEquals(PeakHour(9, 75 * 60_000L), peakUsageHour(hourly))
        assertEquals(0L, hourly[14])
        assertNull(peakUsageHour(screenHourlyTotals(History(), day, day.plusDays(1), zone)))
    }

    @Test fun appSummaryIncludesOnlyRequestedAppAndCountsSessionStarts() {
        val day = LocalDate.of(2026, 12, 24)
        val history = History(
            apps = listOf(
                AppUsage(day.toString(), "a", 100, 160, true),
                AppUsage(day.toString(), "a", 170, 200, false),
                AppUsage(day.minusDays(1).toString(), "a", 10, 30, true),
                AppUsage(day.toString(), "b", 100, 500, true)
            ),
            rules = listOf(AppRule("a", category = "Social"))
        )
        val summary = appUsageSummary(history, "a", day)
        assertEquals(90L, summary.todayDuration)
        assertEquals(1, summary.todaySessions)
        assertEquals("Social", summary.rule?.category)
        assertEquals(20L, summary.dailyDurations[5])
        assertEquals(90L, summary.dailyDurations[6])
        assertEquals(listOf(170L, 100L, 10L), summary.sessions.map { it.start })
    }

    @Test fun categoryTotalsPreferSavedRules() {
        val apps = listOf(AppTotal("a", 30, 1), AppTotal("b", 20, 1), AppTotal("c", 10, 1))
        val totals = categoryTotals(apps, listOf(AppRule("a", category = "Work"))) {
            if (it == "b") "Work" else "Other"
        }
        assertEquals(listOf("Work" to 50L, "Other" to 10L), totals)
    }

    @Test fun categoryPercentagesAddUpToOneHundred() {
        assertEquals(listOf(34, 33, 33), categoryPercentages(listOf(1L, 1L, 1L)))
        assertEquals(listOf(75, 25, 0), categoryPercentages(listOf(3L, 1L, 0L)))
        assertEquals(listOf(0, 0), categoryPercentages(listOf(0L, 0L)))
    }

    @Test fun dailySessionHistoryUsesDurationAndClipsMidnightContinuations() {
        val day = LocalDate.of(2026, 12, 24)
        val zone = ZoneId.of("UTC")
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val hour = 3_600_000L
        val sessions = listOf(
            UsageSession("a", start - hour, start + 2 * hour, true),
            UsageSession("a", start + 4 * hour, start + 7 * hour, true),
            UsageSession("a", start + 8 * hour, start + 10 * hour, true),
            UsageSession("a", start - 3 * hour, start, true),
            UsageSession("a", start + 24 * hour, start + 25 * hour, true)
        )
        val result = sessionsForDay(sessions, day, zone)
        assertEquals(listOf(3 * hour, 2 * hour, 2 * hour), result.map { it.duration })
        assertEquals(listOf(start + 4 * hour, start + 8 * hour, start), result.map { it.start })
        assertFalse(result.last().beginsSession)
    }
}
