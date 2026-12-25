package com.example.daylens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.daylens.cloud.LeaderboardEntry
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.screens.LeaderboardRow
import com.example.daylens.ui.screens.CloudSyncPrompt
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LeaderboardUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rowShowsRankDeviceAndScreenTime() {
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                LeaderboardRow(LeaderboardEntry("one", "Pixel", 1, 3_600_000))
            }
        }
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("Pixel").assertIsDisplayed()
        compose.onNodeWithText("1h 0m").assertIsDisplayed()
    }

    @Test fun cloudPromptShowsConsentBeforeEnabling() {
        var enabled = false
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                CloudSyncPrompt(configured = true, onEnable = { enabled = true })
            }
        }
        compose.onNodeWithText("Join the leaderboard").assertIsDisplayed()
        compose.onNodeWithText("Enable cloud sync").performClick()
        compose.onNodeWithText("Cloud sync data").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        org.junit.Assert.assertFalse(enabled)
    }
}
