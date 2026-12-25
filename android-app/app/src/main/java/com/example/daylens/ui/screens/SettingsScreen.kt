package com.example.daylens.ui.screens

import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.CloudSync as CloudSyncIcon
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.daylens.data.Settings
import com.example.daylens.data.ThemeMode
import com.example.daylens.data.MAX_DEVICE_NAME_LENGTH
import com.example.daylens.data.defaultDeviceName
import com.example.daylens.cloud.CloudSync
import com.example.daylens.ui.components.*
import com.example.daylens.ui.util.openSettings
import com.example.daylens.ui.theme.DaylensSpace

@Composable
private fun SettingsItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 72.dp).padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlyphIcon(Glyph.RIGHT, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(settings: Settings, access: Boolean, onBack: () -> Unit, onTheme: (ThemeMode) -> Unit,
    onCloud: (Boolean) -> Unit, cloudActivity: CloudSync.Activity,
    onRetryCloud: () -> Unit, onDeviceName: (String) -> Unit) {
    val context = LocalContext.current
    val defaultName = remember(context) { defaultDeviceName(context) }
    val deviceName = settings.deviceName ?: defaultName
    var dialog by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        DetailHeader("Settings", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = DaylensSpace.Screen).padding(bottom = 24.dp)) {
            SettingsItem(Icons.Outlined.Palette, "Theme", when (settings.theme) {
                ThemeMode.SYSTEM -> "System default"
                ThemeMode.LIGHT -> "Light"
                ThemeMode.DARK -> "Dark"
            }) { dialog = "theme" }
            SettingsItem(Icons.Outlined.Key, "Usage Access", if (access) "Granted" else "Permission required") {
                openSettings(context, AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)
            }
            SettingsItem(Icons.Outlined.PhoneAndroid, "Device name", deviceName) { dialog = "deviceName" }
            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CloudSyncIcon, null, Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Cloud sync", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    val status = when {
                        !CloudSync.configured -> "API configuration required"
                        !settings.cloudEnabled -> "Off"
                        cloudActivity == CloudSync.Activity.RUNNING -> "Syncing"
                        cloudActivity == CloudSync.Activity.QUEUED -> "Waiting to sync"
                        settings.cloudUploaded > 0 -> "Last synced ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(settings.cloudUploaded))}"
                        else -> "On"
                    }
                    Text(status, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = settings.cloudEnabled, modifier = Modifier.semantics { contentDescription = "Cloud sync" },
                    enabled = CloudSync.configured || settings.cloudEnabled,
                    onCheckedChange = { if (it) dialog = "cloud" else onCloud(false) })
            }
            if (settings.cloudEnabled && CloudSync.configured) {
                Row(Modifier.fillMaxWidth().padding(start = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onRetryCloud, enabled = cloudActivity != CloudSync.Activity.RUNNING) {
                        Text(if (cloudActivity == CloudSync.Activity.RUNNING) "Syncing..." else "Sync now")
                    }
                }
            }
        }
    }
    if (dialog == "cloud") {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Cloud sync data") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sync uploads app usage, screen time, unlocks, categories and settings to the Daylens cloud.")
                    Text("Device details and a random installation ID are also included. The device name may contain a personal name.")
                    Text("Turning sync off stops uploads. Existing cloud data stays there.")
                    if (!CloudSync.configured) Text("Configure an HTTPS API URL and token in the app build to enable sync.")
                }
            },
            confirmButton = { TextButton(onClick = { onCloud(true); dialog = "" }) {
                Text("Enable sync")
            } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } })
    }
    if (dialog == "deviceName") {
        var draft by rememberSaveable { mutableStateOf(deviceName) }
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("Device name") },
            text = {
                Column {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.filterNot(Char::isISOControl).take(MAX_DEVICE_NAME_LENGTH) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("This name is used in Daylens cloud sync.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = draft.isNotBlank(), onClick = { onDeviceName(draft.trim()); dialog = "" }) {
                    Text("Save")
                }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
    if (dialog == "theme") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Theme") },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(Modifier.fillMaxWidth().clickable { onTheme(mode); dialog = "" }.height(42.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (settings.theme == mode) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                            null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(if (mode == ThemeMode.SYSTEM) "System default" else mode.name.lowercase().replaceFirstChar { it.titlecase() })
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } })
}
