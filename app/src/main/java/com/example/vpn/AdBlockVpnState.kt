package com.example.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class NetworkTransportType {
    NONE,
    WIFI,
    CELLULAR,
    OTHER
}

data class VpnRuntimeState(
    val isRunning: Boolean = false,
    val hasInternet: Boolean = true,
    val transportType: NetworkTransportType = NetworkTransportType.NONE,
    val sessionBlockedCount: Int = 0,
    val sessionInspectedQueries: Int = 0,
    val lastBlockedDomain: String? = null,
    val errorMessage: String? = null
)

object AdBlockVpnState {
    private val _state = MutableStateFlow(VpnRuntimeState())
    val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

    fun setRunning(running: Boolean) {
        _state.update {
            it.copy(
                isRunning = running,
                errorMessage = if (running) null else it.errorMessage,
                sessionBlockedCount = if (running) it.sessionBlockedCount else 0,
                sessionInspectedQueries = if (running) it.sessionInspectedQueries else 0
            )
        }
    }

    fun setConnectivity(hasInternet: Boolean, transport: NetworkTransportType) {
        _state.update { it.copy(hasInternet = hasInternet, transportType = transport) }
    }

    fun recordInspectedQuery() {
        _state.update { it.copy(sessionInspectedQueries = it.sessionInspectedQueries + 1) }
    }

    fun recordBlocked(domain: String) {
        _state.update {
            it.copy(
                sessionBlockedCount = it.sessionBlockedCount + 1,
                lastBlockedDomain = domain
            )
        }
    }

    fun setError(message: String?) {
        _state.update { it.copy(errorMessage = message) }
    }
}
