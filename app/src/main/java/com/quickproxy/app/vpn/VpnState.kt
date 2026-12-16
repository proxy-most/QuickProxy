package com.quickproxy.app.vpn

import com.quickproxy.app.model.ProxyConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class VpnConnectionState {
    data object Disconnected : VpnConnectionState()
    data class Connecting(val config: ProxyConfig) : VpnConnectionState()
    data class Connected(val config: ProxyConfig, val connectedSinceMs: Long) : VpnConnectionState()
    data class Error(val message: String) : VpnConnectionState()
}

object VpnStateHolder {
    private val _state = MutableStateFlow<VpnConnectionState>(VpnConnectionState.Disconnected)
    val state: StateFlow<VpnConnectionState> = _state.asStateFlow()

    fun update(newState: VpnConnectionState) {
        _state.value = newState
    }
}
