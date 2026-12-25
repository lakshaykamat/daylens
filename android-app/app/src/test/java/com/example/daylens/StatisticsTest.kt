package com.example.daylens

import com.example.daylens.data.*
import com.example.daylens.domain.statistics.*
import com.example.daylens.ui.format.durationText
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
}
