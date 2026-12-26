package com.example.daylens.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.daylens.cloud.CloudNotifications
import com.example.daylens.presentation.DaylensViewModel
import com.example.daylens.ui.components.*
import com.example.daylens.ui.screens.*
import com.example.daylens.ui.theme.DayLensTheme
import java.time.Instant
import java.time.ZoneId

private data class Destination(val id: String, val label: String, val icon: Glyph)
private val destinations = listOf(
    Destination("today", "Today", Glyph.CALENDAR),
    Destination("apps", "Apps", Glyph.APPS),
    Destination("analytics", "Analytics", Glyph.CHART),
    Destination("leaderboard", "Leaderboard", Glyph.LEADERBOARD)
)

@Composable
fun DaylensApp(model: DaylensViewModel) {
    val loadedHistory by model.history.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val access by model.access.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val syncError by model.syncError.collectAsStateWithLifecycle()
    val initialLoading by model.initialLoading.collectAsStateWithLifecycle()
    val cloudActivity by model.cloudActivity.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notificationRevision by remember { mutableIntStateOf(0) }
    var askedForAlerts by rememberSaveable { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationRevision++
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notificationRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val alertsEnabled = remember(context, notificationRevision) { CloudNotifications.canPost(context) }
    fun requestAlerts() {
        if (CloudNotifications.needsPermission(context) && !askedForAlerts) {
            askedForAlerts = true
            permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(CloudNotifications.settingsIntent(context))
        }
    }
    fun setCloud(enabled: Boolean) {
        model.cloud(enabled)
        if (enabled && CloudNotifications.needsPermission(context) && !askedForAlerts) requestAlerts()
    }
    val history = loadedHistory ?: run {
        DayLensTheme(settings.theme) { UsageLoading() }
        return
    }
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val observedUntil = minOf(now, settings.lastSync)
    var route by rememberSaveable { mutableStateOf("today") }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var savedAccess by rememberSaveable { mutableStateOf(false) }
    val stateHolder = rememberSaveableStateHolder()
    LaunchedEffect(access) { if (access) savedAccess = true }
    val onboarding = !access && !savedAccess && history.apps.isEmpty() && history.screen.isEmpty() && history.unlocks.isEmpty()
    BackHandler(detail != null || showSettings) {
        if (detail != null) detail = null else showSettings = false
    }
    DayLensTheme(settings.theme) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (!onboarding && detail == null && !showSettings && route == "today") {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                            ScreenHeader("Daylens", onSettings = { showSettings = true }, showLogo = true)
                        }
                    }
                }
            },
            bottomBar = {
                if (!onboarding && !showSettings) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                        destinations.forEach { item ->
                            NavigationBarItem(
                                selected = route == item.id,
                                onClick = { detail = null; route = item.id },
                                icon = { GlyphIcon(item.icon, filled = route == item.id) },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when {
                    onboarding -> OnboardingScreen()
                    detail != null -> AppDetailsScreen(detail!!, history, today, model::category) { detail = null }
                    showSettings -> SettingsScreen(settings, access, { showSettings = false }, model::theme,
                        { setCloud(it) }, cloudActivity, { model.syncCloudNow() }, { model.deviceName(it) },
                        alertsEnabled, { requestAlerts() })
                    else -> stateHolder.SaveableStateProvider(route) {
                        when (route) {
                            "today" -> HomeScreen(history, today, observedUntil, access, syncError,
                                { detail = it }, { route = "apps" }, initialLoading)
                            "apps" -> AppsScreen(history, today) { detail = it }
                            "analytics" -> AnalyticsScreen(history, today, { detail = it }, { showSettings = true })
                            "leaderboard" -> LeaderboardScreen(
                                settings.cloudEnabled, settings.cloudUploaded,
                                onEnableCloud = { setCloud(true) }, onSettings = { showSettings = true }
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
