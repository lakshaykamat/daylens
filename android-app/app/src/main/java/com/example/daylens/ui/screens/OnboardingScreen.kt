package com.example.daylens.ui.screens

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.daylens.ui.components.*
import com.example.daylens.ui.util.openSettings

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DaylensLogo(Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("Daylens", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(90.dp))
        GlyphIcon(Glyph.CLOCK, Modifier.size(108.dp), MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(34.dp))
        Text("Welcome to Daylens", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Minimal, privacy-first screen-time tracking.", textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(38.dp))
        OnboardingBenefit(Glyph.SHIELD, "100% Local & Private", "Your usage data stays on your device by default.")
        OnboardingBenefit(Glyph.LENS, "Zero Cloud Sync", "No accounts or tracking; cloud sync is off by default.")
        OnboardingBenefit(Glyph.UNLOCK, "Usage Access", "Required to measure active app screen time.")
        Spacer(Modifier.height(60.dp))
        Button(onClick = { openSettings(context, AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS) },
            modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Open Android Settings") }
        Spacer(Modifier.height(8.dp))
        Text("Select Daylens and enable Usage Access, then return here.",
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OnboardingBenefit(icon: Glyph, title: String, description: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        GlyphIcon(icon, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
