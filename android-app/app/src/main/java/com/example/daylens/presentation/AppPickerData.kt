package com.example.daylens.presentation

import android.content.Context
import android.content.Intent
import com.example.daylens.data.History
import com.example.daylens.tracking.AppCatalog
import java.time.LocalDate

data class AppChoice(
    val packageName: String, val label: String, val category: String,
    val duration: Long, val sessions: Int
)

fun launcherPackages(context: Context): List<String> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }
}

fun appChoices(context: Context, installed: List<String>, history: History, day: LocalDate): List<AppChoice> {
    val rules = history.rules.associateBy { it.packageName }
    val usage = history.apps.filter { it.day == day.toString() }.groupBy { it.packageName }
    return (installed + history.apps.map { it.packageName }).distinct().map { pkg ->
        val rows = usage[pkg].orEmpty()
        AppChoice(pkg, AppCatalog.label(context, pkg),
            rules[pkg]?.category ?: AppCatalog.category(context, pkg),
            rows.sumOf { it.end - it.start }, rows.count { it.beginsSession })
    }
}
