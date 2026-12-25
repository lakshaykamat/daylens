package com.example.daylens.data

import android.content.Context
import androidx.room.withTransaction
import com.example.daylens.tracking.AndroidUsageSource
import com.example.daylens.tracking.UsageEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class History(
    val apps: List<AppUsage> = emptyList(),
    val screen: List<ScreenUsage> = emptyList(),
    val unlocks: List<Unlock> = emptyList(),
    val rules: List<AppRule> = emptyList()
)
data class CloudDay(
    val apps: List<AppUsage> = emptyList(),
    val screen: List<ScreenUsage> = emptyList(),
    val unlocks: List<Unlock> = emptyList()
)
data class CloudSnapshot(val history: History, val settings: Settings)

class UsageRepository(context: Context) {
    private val source = AndroidUsageSource(context.applicationContext)
    private val db = DaylensDatabase.get(context)
    private val dao = db.usage()
    val preferences = Preferences(context)
    val history = combine(dao.observeApps(), dao.observeScreen(), dao.observeUnlocks(), dao.observeRules()) {
        apps, screen, unlocks, rules -> History(apps, screen, unlocks, rules)
    }
    fun hasAccess() = source.hasAccess()

    private suspend fun purgeBeforeCutoff() {
        val cutoff = preferences.values.first().historyStart
        if (cutoff > 0) db.withTransaction {
            dao.removeAppsBefore(cutoff)
            dao.removeScreenBefore(cutoff)
            dao.removeUnlocksBefore(cutoff)
        }
    }

    suspend fun cloudSnapshot(): CloudSnapshot = mutex.withLock {
        purgeBeforeCutoff()
        db.withTransaction {
            CloudSnapshot(History(dao.allApps(), dao.allScreen(), dao.allUnlocks(), dao.allRules()),
                preferences.values.first())
        }
    }

    suspend fun setTheme(theme: ThemeMode) = mutex.withLock { preferences.theme(theme) }

    suspend fun sync(now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!source.hasAccess()) return@withLock false
            val settings = preferences.values.first()
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            fun start(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val earliest = today.minusDays(6)
            val lastDay = if (settings.lastSync in 1..now)
                Instant.ofEpochMilli(settings.lastSync).atZone(zone).toLocalDate().minusDays(1)
            else earliest
            val firstDay = maxOf(earliest, minOf(lastDay, today.minusDays(1)))
            val from = maxOf(start(firstDay), settings.historyStart)
            if (from >= now) return@withLock false
            // A lookback establishes sessions that crossed the first midnight.
            val events = source.events(start(firstDay.minusDays(1)), now) ?: return@withLock false
            if (events.isEmpty()) return@withLock false
            val result = UsageEngine.calculate(events, from, now)
            val apps = result.apps.filter { source.isAppUsage(it.app) }.flatMap { span ->
                val clipped = maxOf(from, span.start)
                UsageEngine.splitDays(clipped, span.end, zone, span.start >= from).map {
                    AppUsage(it.day.toString(), span.app, it.start, it.end, it.beginsSession)
                }
            }
            val screen = result.screen.flatMap { span ->
                UsageEngine.splitDays(span.start, span.end, zone, false).map {
                    ScreenUsage(it.day.toString(), it.start, it.end)
                }
            }
            val unlocks = result.unlocks.distinct().map {
                Unlock(it, Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString())
            }
            if (!source.hasAccess()) return@withLock false
            val first = Instant.ofEpochMilli(from).atZone(zone).toLocalDate().toString()
            db.withTransaction {
                val guards = dao.guards(first, today.toString()).associate { it.day to it.preserveUntil }
                val preservedApps = guards.flatMap { (day, until) ->
                    dao.dayApps(day).mapNotNull {
                        val end = minOf(it.end, until)
                        if (end > it.start) it.copy(end = end) else null
                    }
                }
                val preservedScreen = guards.flatMap { (day, until) ->
                    dao.dayScreen(day).mapNotNull {
                        val end = minOf(it.end, until)
                        if (end > it.start) it.copy(end = end) else null
                    }
                }
                val preservedUnlocks = guards.flatMap { (day, until) -> dao.dayUnlocks(day).filter { it.time < until } }
                dao.deleteApps(first, today.toString())
                dao.deleteScreen(first, today.toString())
                dao.deleteUnlocks(first, today.toString())
                val newApps = apps.mapNotNull {
                    val start = maxOf(it.start, guards[it.day] ?: 0)
                    if (it.end > start) it.copy(start = start, beginsSession = it.beginsSession && start == it.start) else null
                }
                val newScreen = screen.mapNotNull {
                    val start = maxOf(it.start, guards[it.day] ?: 0)
                    if (it.end > start) it.copy(start = start) else null
                }
                val newUnlocks = unlocks.filter { it.time >= (guards[it.day] ?: 0) }
                dao.putApps(preservedApps + newApps)
                dao.putScreen(preservedScreen + newScreen)
                dao.putUnlocks(preservedUnlocks + newUnlocks)
            }
            preferences.synced(now)
            true
        }
    }

    suspend fun setCategory(pkg: String, category: String) = mutex.withLock {
        val rule = dao.rule(pkg) ?: AppRule(pkg)
        dao.putRule(rule.copy(category = category))
    }
    companion object { private val mutex = Mutex() }
}
