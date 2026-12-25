package com.example.daylens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.daylens.data.History
import com.example.daylens.data.ThemeMode
import com.example.daylens.ui.screens.HomeScreen
import com.example.daylens.ui.theme.DayLensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class UiStatesTest {
    @get:Rule val compose = createComposeRule()

    private fun show(access: Boolean, loading: Boolean) {
        compose.setContent {
            DayLensTheme(ThemeMode.LIGHT) {
                HomeScreen(History(), LocalDate.now(), System.currentTimeMillis(), access,
                    syncError = false, onApp = {}, onAll = {}, loading = loading)
            }
        }
    }

    @Test fun permissionStateOffersSettings() {
        show(access = false, loading = false)
        compose.onNodeWithText("Usage Access Required").assertIsDisplayed()
        compose.onNodeWithText("Open Android Settings").assertIsDisplayed()
    }

    @Test fun loadingStatePrecedesEmptyState() {
        show(access = true, loading = true)
        compose.onNodeWithText("Loading usage...").assertIsDisplayed()
        compose.onNodeWithText("No Data Available Yet").assertDoesNotExist()
    }

    @Test fun emptyStateExplainsWhenDataAppears() {
        show(access = true, loading = false)
        compose.onNodeWithText("No Data Available Yet").assertIsDisplayed()
    }
}
