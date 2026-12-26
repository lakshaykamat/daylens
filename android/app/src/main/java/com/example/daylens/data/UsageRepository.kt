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
import java.util.UUID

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
data class CloudSnapshot(val pending: CloudPendingDay, val data: CloudDay)

class UsageRepository(context: Context) {
    private val source = AndroidUsageSource(context.applicationContext)
    private val db = DaylensDatabase.get(context)
    private val dao = db.usage()
    val preferences = Preferences(context)
    val history = combine(dao.observeApps(), dao.observeScreen(), dao.observeUnlocks(), dao.observeRules()) {
        apps, screen, unlocks, rules -> History(apps, screen, unlocks, rules)
    }
    fun hasAccess() = source.hasAccess()

    private suspend fun markDaysPending(days: Collection<String>) {
        if (days.isEmpty()) return
        val token = UUID.randomUUID().toString()
        dao.markPending(days.map { CloudPendingDay(it, token) })
    }

    private suspend fun purgeBeforeCutoff() {
        val cutoff = preferences.values.first().historyStart
        if (cutoff > 0 && preferences.needsHistoryPurge(cutoff)) {
            db.withTransaction {
                val days = dao.daysBefore(cutoff)
                dao.removeAppsBefore(cutoff)
                dao.removeScreenBefore(cutoff)
                dao.removeUnlocksBefore(cutoff)
                markDaysPending(days)
            }
            preferences.historyPurged(cutoff)
        }
    }

    suspend fun pendingCloudDays(): List<CloudPendingDay> {
        purgeBeforeCutoff()
        return dao.pendingDays()
    }

    suspend fun cloudBatch(pending: List<CloudPendingDay>): List<CloudSnapshot> = db.withTransaction {
        if (pending.isEmpty()) return@withTransaction emptyList()
        val days = pending.map { it.day }
        val apps = dao.appsForDays(days).groupBy { it.day }
        val screen = dao.screenForDays(days).groupBy { it.day }
        val unlocks = dao.unlocksForDays(days).groupBy { it.day }
        pending.map { CloudSnapshot(it, CloudDay(apps[it.day].orEmpty(), screen[it.day].orEmpty(), unlocks[it.day].orEmpty())) }
    }

    suspend fun acknowledgeCloudDays(days: List<CloudPendingDay>) = db.withTransaction {
        days.forEach { dao.acknowledgeDay(it.day, it.token) }
    }

    suspend fun queueAllCloudDays() = db.withTransaction { dao.seedAllDays(UUID.randomUUID().toString()) }
    suspend fun cloudRules() = dao.allRules()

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
                val before = History(dao.appsInRange(first, today.toString()), dao.screenInRange(first, today.toString()),
                    dao.unlocksInRange(first, today.toString()))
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
                val newApps = apps.mapNotNull {
                    val start = maxOf(it.start, guards[it.day] ?: 0)
                    if (it.end > start) it.copy(start = start, beginsSession = it.beginsSession && start == it.start) else null
                }
                val newScreen = screen.mapNotNull {
                    val start = maxOf(it.start, guards[it.day] ?: 0)
                    if (it.end > start) it.copy(start = start) else null
                }
                val newUnlocks = unlocks.filter { it.time >= (guards[it.day] ?: 0) }
                val after = History(preservedApps + newApps, preservedScreen + newScreen, preservedUnlocks + newUnlocks)
                val changed = changedUsageDays(before, after)
                if (changed.isNotEmpty()) {
                    changed.forEach { day ->
                        dao.deleteApps(day, day)
                        dao.deleteScreen(day, day)
                        dao.deleteUnlocks(day, day)
                    }
                    dao.putApps(after.apps.filter { it.day in changed })
                    dao.putScreen(after.screen.filter { it.day in changed })
                    dao.putUnlocks(after.unlocks.filter { it.day in changed })
                    markDaysPending(changed)
                }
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

internal fun changedUsageDays(before: History, after: History): Set<String> {
    fun <T> differences(old: List<T>, new: List<T>, day: (T) -> String): Set<String> {
        val oldByDay = old.groupBy(day).mapValues { it.value.toSet() }
        val newByDay = new.groupBy(day).mapValues { it.value.toSet() }
        return (oldByDay.keys + newByDay.keys).filterTo(mutableSetOf()) {
            oldByDay[it].orEmpty() != newByDay[it].orEmpty()
        }
    }
    return differences(before.apps, after.apps) { it.day } +
        differences(before.screen, after.screen) { it.day } + differences(before.unlocks, after.unlocks) { it.day }
}
