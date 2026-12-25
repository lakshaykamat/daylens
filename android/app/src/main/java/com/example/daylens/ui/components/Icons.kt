package com.example.daylens.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.daylens.tracking.AppCatalog

enum class Glyph { LENS, HOME, CALENDAR, APPS, CHART, LEADERBOARD, HEART, SEARCH, SETTINGS, BACK, LEFT, RIGHT, UNLOCK, SHIELD, CLOCK, CHECK, BELL }

@Composable
fun GlyphIcon(
    glyph: Glyph, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, filled: Boolean = false
) {
    val outlined = when (glyph) {
        Glyph.LENS -> Icons.Outlined.Adjust
        Glyph.HOME -> Icons.Outlined.Home
        Glyph.CALENDAR -> Icons.Outlined.CalendarMonth
        Glyph.APPS -> Icons.Outlined.GridView
        Glyph.CHART -> Icons.Outlined.ShowChart
        Glyph.LEADERBOARD -> Icons.Outlined.EmojiEvents
        Glyph.HEART -> Icons.Outlined.FavoriteBorder
        Glyph.SEARCH -> Icons.Outlined.Search
        Glyph.SETTINGS -> Icons.Outlined.Settings
        Glyph.BACK -> Icons.Outlined.ArrowBack
        Glyph.LEFT -> Icons.Outlined.ChevronLeft
        Glyph.RIGHT -> Icons.Outlined.ChevronRight
        Glyph.UNLOCK -> Icons.Outlined.LockOpen
        Glyph.SHIELD -> Icons.Outlined.Shield
        Glyph.CLOCK -> Icons.Outlined.Schedule
        Glyph.CHECK -> Icons.Outlined.Check
        Glyph.BELL -> Icons.Outlined.Notifications
    }
    val image = if (filled) when (glyph) {
        Glyph.HOME -> Icons.Filled.Home
        Glyph.CALENDAR -> Icons.Filled.CalendarMonth
        Glyph.APPS -> Icons.Filled.GridView
        Glyph.CHART -> Icons.Filled.ShowChart
        Glyph.LEADERBOARD -> Icons.Filled.EmojiEvents
        Glyph.HEART -> Icons.Filled.Favorite
        else -> outlined
    } else outlined
    val description = when (glyph) {
        Glyph.SETTINGS -> "Settings"
        Glyph.BACK -> "Back"
        Glyph.LEFT -> "Previous"
        Glyph.RIGHT -> "Next"
        else -> null
    }
    Icon(imageVector = image, contentDescription = description, modifier = modifier.size(24.dp), tint = color)
}

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(context, pkg) {
        runCatching { AppCatalog.icon(context, pkg)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
    }
    val label = remember(context, pkg) { AppCatalog.label(context, pkg) }
    Surface(
        modifier = modifier.size(32.dp), shape = androidx.compose.foundation.shape.CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize().padding(2.dp))
            else Text(label.take(1).uppercase(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
        }
    }
}
