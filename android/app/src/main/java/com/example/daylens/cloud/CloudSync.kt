package com.example.daylens.cloud

import android.content.Context
import android.os.Build
import androidx.work.*
import com.example.daylens.BuildConfig
import com.example.daylens.data.CloudPendingDay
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
                requests.any { it.state == WorkInfo.State.ENQUEUED } ||
                    periodic.any { it.state == WorkInfo.State.ENQUEUED && it.runAttemptCount > 0 } -> Activity.QUEUED
                else -> Activity.IDLE
            }
        }
    }

    fun schedule(context: Context) {
        if (!configured) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val periodic = PeriodicWorkRequestBuilder<CloudWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(24, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, CloudRetryPolicy.BACKOFF_MINUTES, TimeUnit.MINUTES)
            .setInputData(workDataOf("daily" to true)).setConstraints(constraints).build()
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(HIDE)
            enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, periodic)
        }
    }

    fun request(context: Context) {
        if (!configured) return
        val request = OneTimeWorkRequestBuilder<CloudWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, CloudRetryPolicy.BACKOFF_MINUTES, TimeUnit.MINUTES)
            .setInputData(workDataOf("manual" to true)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(REQUEST, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        CloudNotifications.clear(context)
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
            check(state.edit().remove("settingsHash").commit())
            post(endpoint, id, "leaderboard/hide", "{}".toByteArray(Charsets.UTF_8))
            check(state.edit().putBoolean("leaderboardHidden", true).commit())
        }
    }

    private data class Change(val pending: CloudPendingDay, val body: JSONObject)

    internal suspend fun upload(context: Context, manual: Boolean) = withContext(Dispatchers.IO) {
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
            val repository = UsageRepository(context)
            if (state.getString("endpoint", null) != endpoint) {
                repository.queueAllCloudDays()
                check(state.edit().clear().putString("endpoint", endpoint).commit())
            }
            val id = state.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
                check(state.edit().putString("deviceId", it).commit())
            }
            val pending = repository.pendingCloudDays()
            val currentSettings = preferences.values.first()
            fun safe(value: String?, fallback: String = "Unknown") = value?.takeIf { it.isNotBlank() } ?: fallback
            val name = currentSettings.deviceName ?: defaultDeviceName(context)
            val device = JSONObject().put("deviceName", name)
                .put("manufacturer", safe(Build.MANUFACTURER)).put("brand", safe(Build.BRAND))
                .put("model", safe(Build.MODEL)).put("androidVersion", safe(Build.VERSION.RELEASE))
                .put("androidSdk", Build.VERSION.SDK_INT).put("timeZone", java.util.TimeZone.getDefault().id)
                .put("appVersion", BuildConfig.VERSION_NAME).put("leaderboardVisible", true)
            val settings = CloudCodec.settings(currentSettings, repository.cloudRules())
            // Local refresh time changes on every check. Include it in uploads when something
            // meaningful changes, without waking the network solely for that timestamp.
            val stableSettings = JSONObject(settings.toString()).apply { remove("lastSync") }
            val settingsHash = hash(JSONObject().put("device", device).put("settings", stableSettings).toString())
            var sent = false
            suspend fun send(batch: List<Change>) {
                permitted()
                val days = JSONArray()
                batch.forEach { days.put(it.body) }
                val body = JSONObject().put("device", device).put("settings", settings).put("days", days)
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_BATCH_BYTES) throw CloudFailure("A cloud upload exceeds the size limit.")
                // Keep the dates queued until the response is recorded. A retry replaces
                // the same server documents if the process stops after the request.
                check(state.edit().remove("settingsHash").commit())
                post(endpoint, id, "sync", bytes)
                permitted()
                val edit = state.edit()
                edit.putString("settingsHash", settingsHash).putBoolean("leaderboardHidden", false)
                check(edit.commit())
                repository.acknowledgeCloudDays(batch.map { it.pending })
                sent = true
            }
            val baseSize = JSONObject().put("device", device).put("settings", settings).put("days", JSONArray())
                .toString().toByteArray(Charsets.UTF_8).size
            var size = baseSize
            val batch = mutableListOf<Change>()
            for (days in pending.chunked(31)) {
                permitted()
                val snapshots = repository.cloudBatch(days)
                for (snapshot in snapshots) {
                    val body = CloudCodec.day(snapshot.pending.day, snapshot.data)
                    val change = Change(snapshot.pending, body)
                    val added = body.toString().toByteArray(Charsets.UTF_8).size + 1
                    if (batch.isNotEmpty() && (batch.size == 31 || size + added > MAX_BATCH_BYTES)) {
                        send(batch)
                        batch.clear()
                        size = baseSize
                    }
                    batch.add(change)
                    size += added
                }
            }
            if (manual || batch.isNotEmpty() || state.getString("settingsHash", null) != settingsHash ||
                state.getBoolean("leaderboardHidden", false)) send(batch)
            if (sent) preferences.cloudSuccess(System.currentTimeMillis())
            else if (currentSettings.cloudError != null) preferences.clearCloudError()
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
                status == 429 || status >= 500 -> throw CloudServiceFailure("Cloud API unavailable (HTTP $status).")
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
        val manual = inputData.getBoolean("manual", false)
        if (!manual && !inputData.getBoolean("daily", false)) return Result.success()
        val preferences = Preferences(applicationContext)
        if (!preferences.values.first().cloudEnabled) return Result.success()
        return try {
            if (runAttemptCount == 0) {
                val repository = UsageRepository(applicationContext)
                if (repository.hasAccess()) repository.sync()
            }
            CloudSync.upload(applicationContext, manual)
            CloudNotifications.clear(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (!preferences.values.first().cloudEnabled) return Result.success()
            val reason = when (failure) {
                is CloudFailure, is CloudServiceFailure -> failure.message ?: "Cloud sync failed."
                is UnknownHostException -> "Cannot reach the cloud API. Check your connection."
                is SocketTimeoutException -> "Cloud API timed out."
                is IOException -> "Network error while uploading."
                else -> "Cloud upload could not complete."
            }
            if (CloudRetryPolicy.exhausted(runAttemptCount)) {
                preferences.cloudFailure("Sync failed after ${CloudRetryPolicy.MAX_ATTEMPTS} attempts. $reason")
                CloudNotifications.syncFailed(applicationContext)
                Result.success()
            } else {
                preferences.cloudFailure("$reason Retrying automatically.")
                Result.retry()
            }
        }
    }
}
