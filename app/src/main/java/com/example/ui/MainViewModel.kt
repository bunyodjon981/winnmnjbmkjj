package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ReklamasizApp
import com.example.data.db.BlockedEventEntity
import com.example.data.db.CategoryStat
import com.example.data.db.FilterRuleEntity
import com.example.data.prefs.AppSettings
import com.example.domain.AdBlockEngine
import com.example.domain.FilterConfig
import com.example.domain.FilterDecision
import com.example.vpn.AdBlockVpnState
import com.example.vpn.NetworkTransportType
import com.example.vpn.VpnRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class DomainTestResult(
    val input: String,
    val isBlocked: Boolean,
    val categoryLabel: String?,
    val reason: String
)

data class MainUiState(
    val vpnState: VpnRuntimeState = VpnRuntimeState(),
    val settings: AppSettings = AppSettings(),
    val recentEvents: List<BlockedEventEntity> = emptyList(),
    val totalBlockedCount: Int = 0,
    val todayBlockedCount: Int = 0,
    val totalSavedBytes: Long = 0L,
    val categoryStats: List<CategoryStat> = emptyList(),
    val rules: List<FilterRuleEntity> = emptyList(),
    val logSearchQuery: String = "",
    val selectedLogCategory: String = "Barchasi",
    val testResult: DomainTestResult? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ReklamasizApp
    private val dao = app.database.adBlockDao()
    private val settingsRepo = app.settingsRepository
    private val engine = app.adBlockEngine

    private val searchQueryFlow = MutableStateFlow("")
    private val selectedCategoryFlow = MutableStateFlow("Barchasi")
    private val testResultFlow = MutableStateFlow<DomainTestResult?>(null)

    private val startOfTodayMs: Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    init {
        refreshSystemConnectivity()
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                engine.updateConfig(
                    FilterConfig(
                        blockAppAds = s.blockAppAds,
                        blockWebAds = s.blockWebAds,
                        blockTrackers = s.blockTrackers
                    )
                )
            }
        }
        viewModelScope.launch {
            dao.observeAllRules().collect { rules ->
                engine.updateRules(rules)
            }
        }
    }

    private val countsFlow = combine(
        dao.observeTotalBlockedCount(),
        dao.observeBlockedCountSince(startOfTodayMs),
        dao.observeTotalSavedBytes(),
        dao.observeCategoryStats()
    ) { total, today, bytes, stats ->
        StatsTuple(total, today, bytes, stats)
    }

    private val logsAndRulesFlow = combine(
        dao.observeRecentEvents(),
        dao.observeAllRules(),
        searchQueryFlow,
        selectedCategoryFlow,
        testResultFlow
    ) { events, rules, query, category, testRes ->
        LogsTuple(events, rules, query, category, testRes)
    }

    val uiState: StateFlow<MainUiState> = combine(
        AdBlockVpnState.state,
        settingsRepo.settingsFlow,
        countsFlow,
        logsAndRulesFlow
    ) { vpn, settings, counts, logs ->
        MainUiState(
            vpnState = vpn,
            settings = settings,
            recentEvents = logs.events,
            totalBlockedCount = counts.total,
            todayBlockedCount = counts.today,
            totalSavedBytes = counts.savedBytes,
            categoryStats = counts.stats,
            rules = logs.rules,
            logSearchQuery = logs.query,
            selectedLogCategory = logs.category,
            testResult = logs.testResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun refreshSystemConnectivity() {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val transport = when {
            !hasInternet -> NetworkTransportType.NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            else -> NetworkTransportType.OTHER
        }
        AdBlockVpnState.setConnectivity(hasInternet, transport)
    }

    fun setBlockAppAds(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBlockAppAds(enabled) }
    }

    fun setBlockWebAds(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBlockWebAds(enabled) }
    }

    fun setBlockTrackers(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBlockTrackers(enabled) }
    }

    fun setUpstreamDns(ip: String) {
        viewModelScope.launch { settingsRepo.setUpstreamDns(ip) }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoStartOnBoot(enabled) }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectLogCategory(category: String) {
        selectedCategoryFlow.value = category
    }

    fun clearLogs() {
        viewModelScope.launch { dao.clearBlockedEvents() }
    }

    fun addFilterRule(rawDomain: String, isAllowlist: Boolean, note: String = "") {
        val normalized = AdBlockEngine.normalizeDomain(rawDomain)
        if (normalized.isEmpty() || !normalized.contains('.')) return
        viewModelScope.launch {
            dao.upsertRule(
                FilterRuleEntity(
                    domain = normalized,
                    isAllowlist = isAllowlist,
                    note = note.ifBlank {
                        if (isAllowlist) "Foydalanuvchi oq ro‘yxati" else "Foydalanuvchi qora ro‘yxati"
                    }
                )
            )
        }
    }

    fun deleteFilterRule(id: Long) {
        viewModelScope.launch { dao.deleteRuleById(id) }
    }

    fun testDomain(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        when (val decision = engine.evaluateDomain(trimmed)) {
            is FilterDecision.Blocked -> {
                testResultFlow.update {
                    DomainTestResult(
                        input = decision.domain,
                        isBlocked = true,
                        categoryLabel = decision.category.labelUz,
                        reason = decision.reason
                    )
                }
            }

            is FilterDecision.Allowed -> {
                testResultFlow.update {
                    DomainTestResult(
                        input = decision.domain,
                        isBlocked = false,
                        categoryLabel = null,
                        reason = decision.reason
                    )
                }
            }
        }
    }

    private data class StatsTuple(
        val total: Int,
        val today: Int,
        val savedBytes: Long,
        val stats: List<CategoryStat>
    )

    private data class LogsTuple(
        val events: List<BlockedEventEntity>,
        val rules: List<FilterRuleEntity>,
        val query: String,
        val category: String,
        val testResult: DomainTestResult?
    )
}
