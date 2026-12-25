package com.example.daylens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.daylens.cloud.CloudSync
import com.example.daylens.data.Settings
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.screens.SettingsScreen
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun deviceNameCanBeEdited() {
        var saved: String? = null
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                SettingsScreen(Settings(deviceName = "Old phone"), access = true, onBack = {},
                    onTheme = {}, onCloud = {}, cloudActivity = CloudSync.Activity.IDLE,
                    onRetryCloud = {}, onDeviceName = { saved = it })
            }
        }
        compose.onNodeWithText("Device name").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("My phone")
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { assertEquals("My phone", saved) }
        compose.onNodeWithText("Data details").assertDoesNotExist()
    }
}
