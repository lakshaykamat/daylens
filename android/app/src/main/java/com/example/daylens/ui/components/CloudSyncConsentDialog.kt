package com.example.daylens.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.daylens.cloud.CloudSync

@Composable
fun CloudSyncConsentDialog(onDismiss: () -> Unit, onEnable: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cloud sync data") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sync uploads app usage, screen time, unlocks, categories and settings to the Daylens cloud.")
                Text("Uploads run about once a day. You can also choose Sync now in Settings.")
                Text("Failed uploads retry automatically. Daylens can notify you if all attempts fail.")
                Text("Device details and a random installation ID are also included. The device name may contain a personal name.")
                Text("Devices using the same cloud API token can view synced device names and screen-time totals on the leaderboard.")
                Text("Turning sync off stops uploads and removes this device from the leaderboard when it reconnects. Existing cloud data stays there.")
                if (!CloudSync.configured) Text("Configure an HTTPS API URL and token in the app build to enable sync.")
            }
        },
        confirmButton = {
            TextButton(onClick = onEnable, enabled = CloudSync.configured) { Text("Enable sync") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
