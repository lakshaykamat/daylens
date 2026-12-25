package com.example.daylens.tracking

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable

object AppCatalog {
    val categories = listOf("Social", "Communication", "Entertainment", "Productivity", "Utilities", "Health", "Games", "Education", "News", "Shopping", "Other")
    fun label(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrElse { pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() } }

    fun icon(context: Context, pkg: String): Drawable? = runCatching {
        context.packageManager.getApplicationIcon(pkg)
    }.getOrNull()

    fun category(context: Context, pkg: String): String {
        val p = pkg.lowercase()
        return when {
            listOf("instagram", "facebook", "twitter", "snapchat", "reddit", "tiktok", "threads").any { it in p } -> "Social"
            listOf("whatsapp", "telegram", "messaging", "gmail", "messenger", "discord", "signal").any { it in p } -> "Communication"
            listOf("youtube", "netflix", "spotify", "music", "video", "twitch").any { it in p } -> "Entertainment"
            else -> {
                val category = runCatching { context.packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(-1)
                when (category) {
                    ApplicationInfo.CATEGORY_GAME -> "Games"
                    ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                    ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_IMAGE -> "Entertainment"
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                    ApplicationInfo.CATEGORY_NEWS -> "News"
                    ApplicationInfo.CATEGORY_ACCESSIBILITY -> "Utilities"
                    ApplicationInfo.CATEGORY_MAPS -> "Other"
                    else -> "Other"
                }
            }
        }
    }
}
