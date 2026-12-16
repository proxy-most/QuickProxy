package com.quickproxy.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.quickproxy.app.data.ProxyStorage
import com.quickproxy.app.model.ProxyConfig
import com.quickproxy.app.ui.QuickProxyScreen
import com.quickproxy.app.ui.theme.QuickProxyTheme
import com.quickproxy.app.vpn.ProxyVpnService
import com.quickproxy.app.vpn.VpnConnectionState
import com.quickproxy.app.vpn.VpnStateHolder

class MainActivity : ComponentActivity() {

    private lateinit var storage: ProxyStorage
    private var savedProxies by mutableStateOf<List<ProxyConfig>>(emptyList())
    private var pendingConfig: ProxyConfig? = null

    private val vpnConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingConfig?.let { startVpnWithConfig(it) }
        } else {
            VpnStateHolder.update(
                VpnConnectionState.Error("Нужно разрешить создание VPN-подключения")
            )
        }
        pendingConfig = null
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with VPN regardless of notification permission
        pendingConfig?.let { requestVpnAndStart(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        storage = ProxyStorage(applicationContext)
        savedProxies = storage.loadSavedProxies()
        val initialInput = storage.loadLastInput()

        setContent {
            QuickProxyTheme {
                val vpnState by VpnStateHolder.state.collectAsState()

                QuickProxyScreen(
                    vpnState = vpnState,
                    initialInput = initialInput,
                    savedProxies = savedProxies,
                    onInputChanged = { storage.saveLastInput(it) },
                    onConnect = { config -> initiateConnection(config) },
                    onDisconnect = { ProxyVpnService.stop(this) },
                    onDeleteSaved = { id -> savedProxies = storage.deleteProxy(id) }
                )
            }
        }
    }

    private fun initiateConnection(config: ProxyConfig) {
        pendingConfig = config
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        requestVpnAndStart(config)
    }

    private fun requestVpnAndStart(config: ProxyConfig) {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnConsentLauncher.launch(prepareIntent)
        } else {
            startVpnWithConfig(config)
            pendingConfig = null
        }
    }

    private fun startVpnWithConfig(config: ProxyConfig) {
        savedProxies = storage.saveProxy(config)
        ProxyVpnService.start(this, config)
    }
}
