package com.example.daylens.ui.util

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings

internal fun openSettings(context: Context, action: String) {
    runCatching { context.startActivity(Intent(action)) }
        .onFailure { runCatching { context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) } }
}
