package com.example.daylens.tracking

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserManager

class AndroidUsageSource(private val context: Context) {
    private val launcher by lazy {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }
    fun isAppUsage(pkg: String): Boolean = pkg != launcher && pkg != "android" && pkg != "com.android.systemui"

    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    /** Null means the system could not provide a trustworthy query. */
    fun events(from: Long, until: Long): List<TrackEvent>? {
        if (!hasAccess() || !context.getSystemService(UserManager::class.java).isUserUnlocked) return null
        return try {
            val manager = context.getSystemService(UsageStatsManager::class.java)
            val stream = manager.queryEvents(from, until) ?: return null
            val event = UsageEvents.Event()
            buildList {
                while (stream.hasNextEvent()) {
                    stream.getNextEvent(event)
                    val kind = when (event.eventType) {
                        UsageEvents.Event.ACTIVITY_RESUMED -> EventKind.RESUME
                        UsageEvents.Event.ACTIVITY_PAUSED -> EventKind.PAUSE
                        UsageEvents.Event.SCREEN_INTERACTIVE -> EventKind.SCREEN_ON
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EventKind.SCREEN_OFF
                        UsageEvents.Event.KEYGUARD_SHOWN -> EventKind.LOCK
                        UsageEvents.Event.KEYGUARD_HIDDEN -> EventKind.UNLOCK
                        UsageEvents.Event.DEVICE_SHUTDOWN -> EventKind.SHUTDOWN
                        UsageEvents.Event.DEVICE_STARTUP -> EventKind.STARTUP
                        else -> null
                    } ?: continue
                    val activity = event.className.orEmpty()
                    add(TrackEvent(event.timeStamp, kind, event.packageName.orEmpty(), activity))
                }
            }.takeIf { hasAccess() }
        } catch (_: SecurityException) { null }
    }
}
