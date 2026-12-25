package com.example.daylens.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.daylens.data.History
import com.example.daylens.presentation.AppChoice
import com.example.daylens.presentation.appChoices
import com.example.daylens.presentation.launcherPackages
import com.example.daylens.ui.components.*
import com.example.daylens.ui.format.durationText
import com.example.daylens.ui.theme.DaylensSpace
import java.time.LocalDate

@Composable
fun AppsScreen(history: History, today: LocalDate, onApp: (String) -> Unit) {
    val context = LocalContext.current
    val installed = remember(context) { launcherPackages(context) }
    val apps = remember(context, installed, history, today) { appChoices(context, installed, history, today) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableStateOf("Usage duration") }
    var menu by remember { mutableStateOf(false) }
    val categories = listOf("All") + apps.map { it.category }.distinct().sorted()
    val filtered = apps.filter {
        (category == "All" || it.category == category) &&
            (it.label.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
    }.let { list ->
        when (sort) {
            "Name" -> list.sortedBy { it.label.lowercase() }
            "Sessions" -> list.sortedWith(compareByDescending<AppChoice> { it.sessions }.thenBy { it.label.lowercase() })
            else -> list.sortedWith(compareByDescending<AppChoice> { it.duration }.thenBy { it.label.lowercase() })
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = DaylensSpace.Screen).padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(query, { query = it }, Modifier.weight(1f), singleLine = true,
                leadingIcon = { GlyphIcon(Glyph.SEARCH, Modifier.size(20.dp)) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search") } },
                placeholder = { Text("Search apps...", style = MaterialTheme.typography.bodyLarge) },
                shape = MaterialTheme.shapes.extraLarge,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.Tune, contentDescription = "Sort apps") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("Usage duration", "Sessions", "Name").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; menu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { item ->
                FilterChip(selected = category == item, onClick = { category = item },
                    label = { Text(item, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
            }
        }
        Spacer(Modifier.height(12.dp))
        SegmentTabs(listOf("Duration", "Sessions", "Name"),
            when (sort) { "Sessions" -> 1; "Name" -> 2; else -> 0 }) {
            sort = listOf("Usage duration", "Sessions", "Name")[it]
        }
        Spacer(Modifier.height(16.dp))
        if (filtered.isEmpty()) EmptyMessage("No matching apps.")
        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(filtered, key = { it.packageName }) { app ->
                Row(Modifier.fillMaxWidth().clickable { onApp(app.packageName) }
                    .heightIn(min = 64.dp).padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.packageName, Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${if (app.duration > 0) durationText(app.duration) else "—"} · ${app.sessions} sessions",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
