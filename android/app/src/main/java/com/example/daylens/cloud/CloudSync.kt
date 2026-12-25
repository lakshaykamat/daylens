package com.example.daylens.cloud

import android.content.Context
import android.os.Build
import androidx.work.*
import com.example.daylens.BuildConfig
import com.example.daylens.data.CloudDay
import com.example.daylens.data.Preferences
import com.example.daylens.data.UsageRepository
import com.example.daylens.data.defaultDeviceName
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

object CloudSync {
    private const val PERIODIC = "daylens-cloud-periodic"
    private const val REQUEST = "daylens-cloud-request"
    private const val HIDE = "daylens-leaderboard-hide"
    private const val MAX_BATCH_BYTES = 10 * 1024 * 1024
    private val mutex = Mutex()

    val configured: Boolean
        get() = runCatching {
            val uri = URI(BuildConfig.CLOUD_API_URL)
            uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null &&
                uri.query == null && uri.fragment == null && BuildConfig.CLOUD_API_TOKEN.length >= 32
        }.getOrDefault(false)

    enum class Activity { IDLE, QUEUED, RUNNING }

    fun activity(context: Context) = WorkManager.getInstance(context).let { manager ->
        combine(manager.getWorkInfosForUniqueWorkFlow(REQUEST), manager.getWorkInfosForUniqueWorkFlow(PERIODIC)) { requests, periodic ->
            when {
                (requests + periodic).any { it.state == WorkInfo.State.RUNNING } -> Activity.RUNNING
                requests.any { it.state == WorkInfo.State.ENQUEUED } -> Activity.QUEUED
                else -> Activity.IDLE
            }
        }
    }

    fun schedule(context: Context) {
        if (!configured) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val periodic = PeriodicWorkRequestBuilder<CloudWorker>(15, TimeUnit.MINUTES).setConstraints(constraints).build()
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(HIDE)
            enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
        }
        request(context)
    }

    fun request(context: Context, replace: Boolean = false) {
        if (!configured) return
        val request = OneTimeWorkRequestBuilder<CloudWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(REQUEST,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(PERIODIC)
            cancelUniqueWork(REQUEST)
        }
    }

    fun deviceId(context: Context): String? {
        if (!configured) return null
        val state = context.getSharedPreferences("cloud_upload_state", Context.MODE_PRIVATE)
        return state.getString("deviceId", null)?.takeIf {
            state.getString("endpoint", null) == BuildConfig.CLOUD_API_URL.trimEnd('/')
        }
    }

    fun scheduleHide(context: Context) {
        if (deviceId(context) == null) return
        val state = context.getSharedPreferences("cloud_upload_state", Context.MODE_PRIVATE)
        if (state.getBoolean("leaderboardHidden", false)) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val work = OneTimeWorkRequestBuilder<LeaderboardHideWorker>().setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniqueWork(HIDE, ExistingWorkPolicy.KEEP, work)
    }

    internal suspend fun hideFromLeaderboard(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (Preferences(context).values.first().cloudEnabled) return@withLock
            val id = deviceId(context) ?: return@withLock
            val state = context.getSharedPreferences("cloud_upload_state", Context.MODE_PRIVATE)
            if (state.getBoolean("leaderboardHidden", false)) return@withLock
            val endpoint = BuildConfig.CLOUD_API_URL.trimEnd('/')
            post(endpoint, id, "leaderboard/hide", "{}".toByteArray(Charsets.UTF_8))
            check(state.edit().putBoolean("leaderboardHidden", true).commit())
        }
    }

    private data class Change(val day: String, val body: JSONObject, val hash: String?)

    internal suspend fun upload(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val preferences = Preferences(context)
            suspend fun permitted() {
                currentCoroutineContext().ensureActive()
                if (!preferences.values.first().cloudEnabled) throw CancellationException("Cloud sync disabled")
            }
            permitted()
            if (!configured) throw CloudFailure("Cloud API is not configured.")
            val state = context.getSharedPreferences("cloud_upload_state", Context.MODE_PRIVATE)
            val endpoint = BuildConfig.CLOUD_API_URL.trimEnd('/')
            if (state.getString("endpoint", null) != endpoint) check(state.edit().clear().putString("endpoint", endpoint).commit())
            val id = state.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
                check(state.edit().putString("deviceId", it).commit())
            }
            if (state.getBoolean("leaderboardHidden", false)) {
                check(state.edit().putBoolean("leaderboardHidden", false).commit())
            }
            val snapshot = UsageRepository(context).cloudSnapshot()
            val history = snapshot.history
            val apps = history.apps.groupBy { it.day }
            val screen = history.screen.groupBy { it.day }
            val unlocks = history.unlocks.groupBy { it.day }
            val known = state.all.keys.filter { it.startsWith("day:") }.map { it.removePrefix("day:") }.toSet()
            val dates = (apps.keys + screen.keys + unlocks.keys + known).sorted()
            val changes = dates.mapNotNull { day ->
                val body = CloudCodec.day(day, CloudDay(apps[day].orEmpty(), screen[day].orEmpty(), unlocks[day].orEmpty()))
                val hash = if (body.getBoolean("deleted")) null else hash(body.toString())
                if (state.getString("day:$day", null) == hash) null else Change(day, body, hash)
            }
            fun safe(value: String?, fallback: String = "Unknown") = value?.takeIf { it.isNotBlank() } ?: fallback
            val name = snapshot.settings.deviceName ?: defaultDeviceName(context)
            val device = JSONObject().put("deviceName", name)
                .put("manufacturer", safe(Build.MANUFACTURER)).put("brand", safe(Build.BRAND))
                .put("model", safe(Build.MODEL)).put("androidVersion", safe(Build.VERSION.RELEASE))
                .put("androidSdk", Build.VERSION.SDK_INT).put("timeZone", java.util.TimeZone.getDefault().id)
                .put("appVersion", BuildConfig.VERSION_NAME).put("leaderboardVisible", true)
            val settings = CloudCodec.settings(snapshot)
            suspend fun send(batch: List<Change>) {
                permitted()
                val days = JSONArray()
                batch.forEach { days.put(it.body) }
                val body = JSONObject().put("device", device).put("settings", settings).put("days", days)
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_BATCH_BYTES) throw CloudFailure("A cloud upload exceeds the size limit.")
                post(endpoint, id, "sync", bytes)
                permitted()
                val edit = state.edit()
                batch.forEach {
                    if (it.hash == null) edit.remove("day:${it.day}") else edit.putString("day:${it.day}", it.hash)
                }
                check(edit.commit())
            }
            val baseSize = JSONObject().put("device", device).put("settings", settings).put("days", JSONArray())
                .toString().toByteArray(Charsets.UTF_8).size
            var size = baseSize
            val batch = mutableListOf<Change>()
            for (change in changes) {
                val added = change.body.toString().toByteArray(Charsets.UTF_8).size + 1
                if (batch.isNotEmpty() && (batch.size == 31 || size + added > MAX_BATCH_BYTES)) {
                    send(batch)
                    batch.clear()
                    size = baseSize
                }
                batch.add(change)
                size += added
            }
            if (batch.isNotEmpty() || changes.isEmpty()) send(batch)
            preferences.cloudSuccess(System.currentTimeMillis())
        }
    }

    private fun hash(value: String) = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun post(endpoint: String, id: String, action: String, bytes: ByteArray) {
        val connection = URI("$endpoint/v1/devices/$id/$action").toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.CLOUD_API_TOKEN)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            when {
                status == 404 -> throw CloudFailure("Cloud endpoint was not found (HTTP 404). Update the API deployment.")
                status == 401 || status == 403 -> throw CloudFailure("Cloud API rejected the credentials (HTTP $status).")
                status == 429 || status >= 500 -> throw CloudServiceFailure("Cloud API unavailable (HTTP $status). Retrying.")
                status !in 200..299 -> throw CloudFailure("Cloud upload rejected (HTTP $status).")
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            if (!runCatching { JSONObject(response).optBoolean("ok") }.getOrDefault(false)) {
                throw CloudFailure("Cloud API returned an incompatible response.")
            }
        } finally {
            connection.disconnect()
        }
    }
}

class LeaderboardHideWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            CloudSync.hideFromLeaderboard(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

private class CloudFailure(message: String) : Exception(message)
private class CloudServiceFailure(message: String) : IOException(message)

class CloudWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val preferences = Preferences(applicationContext)
        if (!preferences.values.first().cloudEnabled) return Result.success()
        return try {
            CloudSync.upload(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: CloudFailure) {
            preferences.cloudFailure(failure.message ?: "Cloud sync failed.")
            Result.failure()
        } catch (failure: CloudServiceFailure) {
            preferences.cloudFailure(failure.message ?: "Cloud API is unavailable. Retrying.")
            Result.retry()
        } catch (_: UnknownHostException) {
            preferences.cloudFailure("Cannot reach the cloud API. Check the connection and API address. Retrying.")
            Result.retry()
        } catch (_: SocketTimeoutException) {
            preferences.cloudFailure("Cloud API timed out. Retrying.")
            Result.retry()
        } catch (_: IOException) {
            preferences.cloudFailure("Network error while uploading. Check your connection. Retrying.")
            Result.retry()
        } catch (_: Exception) {
            preferences.cloudFailure("Cloud upload could not complete. Retrying.")
            Result.retry()
        }
    }
}
