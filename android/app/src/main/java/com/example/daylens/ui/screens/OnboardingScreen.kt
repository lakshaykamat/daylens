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
import com.example.daylens.ui.components.DaylensLogo
import com.example.daylens.ui.util.openSettings

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally) {
                DaylensLogo(Modifier.size(64.dp))
                Spacer(Modifier.height(24.dp))
                Text("Welcome to Daylens", style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Understand your screen time and app usage. Your data stays on your device by default.",
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(32.dp))
                Button(onClick = { openSettings(context, AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Open Usage Access Settings")
                }
                Spacer(Modifier.height(10.dp))
                Text("Select Daylens and enable Usage Access to start tracking.",
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
