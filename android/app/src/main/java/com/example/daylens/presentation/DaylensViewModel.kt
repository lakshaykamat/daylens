package com.example.daylens.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.daylens.data.History
import com.example.daylens.data.Settings
import com.example.daylens.data.ThemeMode
import com.example.daylens.data.UsageRepository
import com.example.daylens.cloud.CloudSync
import com.example.daylens.tracking.UsageSyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DaylensViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = UsageRepository(application)
    // Null means the database has not delivered its first usable snapshot yet.
    private val _history = MutableStateFlow<History?>(null)
    val history = _history.asStateFlow()
    private var historyJob: Job? = null
    private var refreshJob: Job? = null
    private var observingHistory = false
    val settings = repo.preferences.values.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    val cloudActivity = CloudSync.activity(application).stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), CloudSync.Activity.IDLE
    )
    private val _access = MutableStateFlow(repo.hasAccess())
    val access = _access.asStateFlow()
    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now = _now.asStateFlow()
    private val _syncError = MutableStateFlow(false)
    val syncError = _syncError.asStateFlow()
    private val _initialLoading = MutableStateFlow(true)
    val initialLoading = _initialLoading.asStateFlow()
    private var scheduled = false
    private var cloudInitialized = false

    private fun observeHistory() {
        if (!observingHistory) return
        if (historyJob?.isActive == true) return
        historyJob = viewModelScope.launch {
            repo.history.collect { _history.value = it }
        }
    }

    fun stopObservingHistory() {
        observingHistory = false
        historyJob?.cancel()
        historyJob = null
    }

    fun tick() { _now.value = System.currentTimeMillis() }

    fun refresh() {
        observingHistory = true
        val previouslyHadAccess = _access.value
        _access.value = repo.hasAccess()
        tick()
        if (!previouslyHadAccess && access.value) {
            historyJob?.cancel()
            historyJob = null
            if (_history.value?.let { it.screen.isNotEmpty() || it.apps.isNotEmpty() || it.unlocks.isNotEmpty() } != true) {
                _history.value = null
            }
            _initialLoading.value = true
        }
        if (!cloudInitialized) {
            cloudInitialized = true
            viewModelScope.launch {
                if (repo.preferences.values.first().cloudEnabled) CloudSync.schedule(getApplication())
                else CloudSync.scheduleHide(getApplication())
            }
        }
        if (!access.value) {
            scheduled = false
            observeHistory()
            _initialLoading.value = false
            return
        }
        if (!scheduled) { UsageSyncWorker.schedule(getApplication()); scheduled = true }
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            try {
                if (_history.value == null) {
                    val cached = repo.history.first()
                    if (cached.screen.isNotEmpty() || cached.apps.isNotEmpty() || cached.unlocks.isNotEmpty()) {
                        _history.value = cached
                        observeHistory()
                    }
                }
                repo.sync()
                _syncError.value = false
                _now.value = System.currentTimeMillis()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _syncError.value = true
            } finally {
                // If there was no cached data, subscribe after sync has finished.
                // The first database emission then includes any newly recorded usage.
                observeHistory()
                _initialLoading.value = false
            }
        }
    }

    fun cloud(enabled: Boolean) = viewModelScope.launch {
        if (enabled && !CloudSync.configured) return@launch
        repo.preferences.cloudEnabled(enabled)
        if (enabled) {
            CloudSync.schedule(getApplication())
        } else {
            CloudSync.cancel(getApplication())
            CloudSync.scheduleHide(getApplication())
        }
        cloudInitialized = true
    }
    fun syncCloudNow() = viewModelScope.launch {
        if (repo.preferences.values.first().cloudEnabled) CloudSync.request(getApplication())
    }
    fun category(pkg: String, value: String) = viewModelScope.launch { repo.setCategory(pkg, value) }
    fun theme(value: ThemeMode) = viewModelScope.launch { repo.setTheme(value) }
    fun deviceName(value: String) = viewModelScope.launch {
        repo.preferences.deviceName(value)
    }
}
