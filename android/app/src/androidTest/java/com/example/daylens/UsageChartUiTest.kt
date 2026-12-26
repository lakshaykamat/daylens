package com.example.daylens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.daylens.data.AppUsage
import com.example.daylens.data.History
import com.example.daylens.data.ScreenUsage
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.screens.AppDetailsScreen
import com.example.daylens.ui.screens.HomeScreen
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class UsageChartUiTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 26)
    private val start = today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val end = start + 30 * 60_000L
    private val history = History(
        apps = listOf(AppUsage(today.toString(), "example.app", start, end, true)),
        screen = listOf(ScreenUsage(today.toString(), start, end))
    )

    @Test fun hourlyChartShowsAverageAndSelectedHour() {
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                HomeScreen(history, today, end, access = true, syncError = false, onApp = {}, onAll = {})
            }
        }
        compose.onNodeWithContentDescription("Hourly activity chart").performScrollTo()
        compose.onNodeWithText("Hourly average · 2m").assertIsDisplayed()
        compose.onNodeWithContentDescription("Hourly activity chart").performTouchInput {
            click(Offset(center.x * 1.04f, center.y))
        }
        compose.onNodeWithText("12:00 · 30m").assertIsDisplayed()
    }

    @Test fun appChartShowsAverageAndSelectedDate() {
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                AppDetailsScreen("example.app", history, today, onCategory = { _, _ -> }, onBack = {})
            }
        }
        compose.onNodeWithContentDescription("7-day usage chart").performScrollTo()
        compose.onNodeWithText("Daily average · 30m").assertIsDisplayed()
        compose.onNodeWithContentDescription("7-day usage chart").performTouchInput {
            click(Offset(center.x * 1.88f, center.y))
        }
        compose.onNodeWithText("Dec 26 · 30m").assertIsDisplayed()
    }
}
