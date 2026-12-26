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
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.format.clockText
import com.example.daylens.ui.screens.AppDetailsScreen
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class SessionHistoryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectingADayChangesSessionHistory() {
        val today = LocalDate.of(2026, 12, 26)
        val zone = ZoneId.systemDefault()
        val todayStart = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val yesterdayStart = today.minusDays(1).atTime(11, 0).atZone(zone).toInstant().toEpochMilli()
        val todayEnd = todayStart + 20 * 60_000L
        val yesterdayEnd = yesterdayStart + 55 * 60_000L
        val history = History(apps = listOf(
            AppUsage(today.toString(), "example.app", todayStart, todayEnd, true),
            AppUsage(today.minusDays(1).toString(), "example.app", yesterdayStart, yesterdayEnd, true)
        ))
        val todayRange = "${clockText(todayStart)} – ${clockText(todayEnd)}"
        val yesterdayRange = "${clockText(yesterdayStart)} – ${clockText(yesterdayEnd)}"
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                AppDetailsScreen("example.app", history, today, onCategory = { _, _ -> }, onBack = {})
            }
        }
        compose.onNodeWithText(todayRange).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(yesterdayRange).assertDoesNotExist()
        compose.onNodeWithContentDescription("7-day usage chart").performScrollTo().performTouchInput {
            click(Offset(center.x * (11f / 7f), center.y))
        }
        compose.onNodeWithText(yesterdayRange).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(todayRange).assertDoesNotExist()
    }
}
