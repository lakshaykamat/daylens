package com.example.daylens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.daylens.data.History
import com.example.daylens.data.ScreenUsage
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.screens.AnalyticsScreen
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@RunWith(AndroidJUnit4::class)
class AnalyticsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun monthNavigationRemainsAvailable() {
        val today = LocalDate.of(2026, 10, 21)
        val monthLabel = DateTimeFormatter.ofPattern("MMMM yyyy")
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                AnalyticsScreen(History(), today, onApp = {}, onSettings = {})
            }
        }
        compose.onNodeWithText("Daily Usage Trend").assertIsDisplayed()
        compose.onNodeWithText("Period summary").assertDoesNotExist()
        compose.onNodeWithText("Compare periods").assertDoesNotExist()
        compose.onNodeWithText("Month").performClick()
        compose.onNodeWithText(today.format(monthLabel)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous").performClick()
        compose.onNodeWithText(today.minusMonths(1).format(monthLabel)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Next").performClick()
        compose.onNodeWithText(today.format(monthLabel)).assertIsDisplayed()
    }

    @Test fun weekdayDurationIsAlignedWithLabel() {
        val today = LocalDate.of(2026, 10, 25)
        fun record(day: LocalDate, minutes: Long): ScreenUsage {
            val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            return ScreenUsage(day.toString(), start, start + minutes * 60_000)
        }
        val history = History(screen = listOf(record(today.minusDays(2), 604), record(today, 180)))
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                AnalyticsScreen(history, today, onApp = {}, onSettings = {})
            }
        }
        compose.onNodeWithText("Weekday", useUnmergedTree = true).performScrollTo()
        val label = compose.onNodeWithText("Weekday", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val value = compose.onNodeWithText("10h 4m", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(value.left > label.left)
        assertTrue(kotlin.math.abs(value.center.y - label.center.y) < 2f)
    }
}
