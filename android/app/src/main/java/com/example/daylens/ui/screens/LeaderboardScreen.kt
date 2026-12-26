package com.example.daylens.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.daylens.cloud.CloudSync
import com.example.daylens.cloud.LeaderboardApi
import com.example.daylens.cloud.LeaderboardEntry
import com.example.daylens.cloud.LeaderboardPeriod
import com.example.daylens.ui.components.EmptyMessage
import com.example.daylens.ui.components.CloudSyncConsentDialog
import com.example.daylens.ui.components.ScreenHeader
import com.example.daylens.ui.components.SegmentTabs
import com.example.daylens.ui.format.durationText
import com.example.daylens.ui.theme.DaylensSpace
import kotlinx.coroutines.CancellationException

private sealed interface BoardState {
    data object Loading : BoardState
    data class Ready(val entries: List<LeaderboardEntry>) : BoardState
    data class Error(val message: String) : BoardState
}

@Composable
fun LeaderboardScreen(
    cloudEnabled: Boolean,
    cloudUploaded: Long,
    onEnableCloud: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val deviceId = remember(context, cloudEnabled, cloudUploaded) {
        if (cloudEnabled) CloudSync.deviceId(context) else null
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Leaderboard", onSettings)
        Column(Modifier.fillMaxSize().padding(horizontal = DaylensSpace.Screen)) {
            when {
                !cloudEnabled -> {
                    CloudSyncPrompt(configured = CloudSync.configured, onEnable = onEnableCloud)
                }
                !CloudSync.configured -> EmptyMessage("Configure the cloud API to view device rankings.")
                deviceId == null -> {
                    EmptyMessage("Choose Sync now in Settings or wait for the daily upload to view the leaderboard.")
                    TextButton(onClick = onSettings) { Text("Open settings") }
                }
                else -> LeaderboardContent(deviceId, cloudUploaded)
            }
        }
    }
}

@Composable
fun CloudSyncPrompt(configured: Boolean, onEnable: () -> Unit) {
    var showConsent by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(68.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(16.dp))
            Text("Join the leaderboard", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (configured) "Enable cloud sync to view rankings and share your screen time."
                else "Cloud sync needs an API configuration in the app build.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = { showConsent = true }, enabled = configured, modifier = Modifier.fillMaxWidth()) {
                Text("Enable cloud sync")
            }
        }
    }
    if (showConsent && configured) {
        CloudSyncConsentDialog(
            onDismiss = { showConsent = false },
            onEnable = { showConsent = false; onEnable() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaderboardContent(deviceId: String, cloudUploaded: Long) {
    var weekly by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val period = if (weekly) LeaderboardPeriod.WEEK else LeaderboardPeriod.TODAY
    var state by remember(period, deviceId, cloudUploaded) { mutableStateOf<BoardState>(BoardState.Loading) }
    var refreshing by remember(period, deviceId) { mutableStateOf(false) }
    LaunchedEffect(period, deviceId, cloudUploaded, refresh) {
        refreshing = true
        try {
            state = try {
                BoardState.Ready(LeaderboardApi.load(period, deviceId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BoardState.Error(error.message ?: "Could not load the leaderboard.")
            }
        } finally {
            refreshing = false
        }
    }
    SegmentTabs(listOf("Today", "Week"), if (weekly) 1 else 0) { weekly = it == 1 }
    Spacer(Modifier.height(12.dp))
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refresh++ }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            when (val current = state) {
                BoardState.Loading -> Unit
                is BoardState.Error -> item {
                    EmptyMessage(current.message)
                    TextButton(onClick = { refresh++ }) { Text("Try again") }
                }
                is BoardState.Ready -> {
                    if (current.entries.isEmpty()) item { EmptyMessage("No synced screen time for this period yet.") }
                    else items(current.entries, key = { it.deviceId }) { LeaderboardRow(it) }
                }
            }
        }
    }
}

@Composable
fun LeaderboardRow(entry: LeaderboardEntry) {
    val (badgeColor, badgeText) = when (entry.rank) {
        1 -> Color(0xFFF3CD78) to Color(0xFF50380E)
        2 -> Color(0xFFD9E4EC) to Color(0xFF29404E)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).background(badgeColor, CircleShape), contentAlignment = Alignment.Center) {
                Text("${entry.rank}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = badgeText)
            }
            Spacer(Modifier.width(8.dp))
            Text(entry.deviceName, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(12.dp))
            Text(durationText(entry.screenTime), style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
