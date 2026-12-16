package com.quickproxy.app.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.quickproxy.app.MainActivity
import com.quickproxy.app.R
import com.quickproxy.app.model.ProxyConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

class ProxyVpnService : VpnService() {

    private var tunInterface: ParcelFileDescriptor? = null
    private var workerThread: Thread? = null
    private val isRunning = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopProxyTunnel()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val configJson = intent.getStringExtra(EXTRA_PROXY_CONFIG)
                if (configJson.isNullOrBlank()) {
                    VpnStateHolder.update(VpnConnectionState.Error("Не переданы настройки прокси"))
                    stopSelf()
                    return START_NOT_STICKY
                }
                val config = try {
                    Json.decodeFromString<ProxyConfig>(configJson)
                } catch (_: Exception) {
                    VpnStateHolder.update(VpnConnectionState.Error("Ошибка чтения настроек прокси"))
                    stopSelf()
                    return START_NOT_STICKY
                }

                startProxyTunnel(config)
                return START_STICKY
            }

            else -> {
                stopProxyTunnel()
                return START_NOT_STICKY
            }
        }
    }

    private fun startProxyTunnel(config: ProxyConfig) {
        // Stop any previous session cleanly before starting a new one
        if (isRunning.get()) {
            stopTunnelInternal()
        }

        VpnStateHolder.update(VpnConnectionState.Connecting(config))
        startForegroundNotification(config)

        if (!Tun2ProxyBridge.isReady()) {
            val details = Tun2ProxyBridge.diagnosticError().ifBlank { "неизвестная ошибка" }
            VpnStateHolder.update(
                VpnConnectionState.Error("Ошибка загрузки libtun2proxy.so: $details")
            )
            stopSelf()
            return
        }

        try {
            val builder = Builder()
                .setSession("QuickProxy (${config.displayAddress()})")
                .setMtu(TUN_MTU)
                .addAddress("10.0.0.2", 24)
                .addRoute("0.0.0.0", 0)
                // Capture IPv6 as well so mobile/Wi-Fi IPv6 traffic cannot bypass the proxy
                .addAddress("fd00::2", 128)
                .addRoute("::", 0)
                // Match tun2proxy's --dns-addr=8.8.8.8 so virtual DNS intercepts all queries
                .addDnsServer("8.8.8.8")

            // CRITICAL: Exclude our own app from the VPN tunnel so libtun2proxy's
            // outbound sockets connect directly to the remote proxy without a routing loop.
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
                // Ignore if unavailable
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            val pfd = builder.establish()
            if (pfd == null) {
                VpnStateHolder.update(
                    VpnConnectionState.Error("Не удалось создать VPN-интерфейс. Разрешите VPN в системе.")
                )
                stopSelf()
                return
            }

            tunInterface = pfd
            isRunning.set(true)
            val proxyUrl = config.toProxyUrl()
            val tunFd = pfd.fd

            VpnStateHolder.update(
                VpnConnectionState.Connected(
                    config = config,
                    connectedSinceMs = System.currentTimeMillis()
                )
            )

            workerThread = Thread({
                val exitCode = Tun2ProxyBridge.nativeRun(
                    proxyUrl = proxyUrl,
                    tunFd = tunFd,
                    mtu = TUN_MTU,
                    dnsStrategy = Tun2ProxyBridge.DNS_VIRTUAL
                )
                val wasRunning = isRunning.getAndSet(false)
                closeTunInterface()

                if (wasRunning && exitCode != 0) {
                    VpnStateHolder.update(
                        VpnConnectionState.Error("Туннель остановился (код $exitCode). Проверьте прокси.")
                    )
                } else if (VpnStateHolder.state.value !is VpnConnectionState.Error) {
                    VpnStateHolder.update(VpnConnectionState.Disconnected)
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }, "QuickProxy-Tun2Proxy").apply {
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            VpnStateHolder.update(
                VpnConnectionState.Error(e.localizedMessage ?: "Ошибка запуска VPN")
            )
            stopTunnelInternal()
            stopSelf()
        }
    }

    private fun stopProxyTunnel() {
        stopTunnelInternal()
        VpnStateHolder.update(VpnConnectionState.Disconnected)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopTunnelInternal() {
        isRunning.set(false)
        try {
            Tun2ProxyBridge.nativeStop()
        } catch (_: Exception) {
        }
        closeTunInterface()
        try {
            workerThread?.join(1500)
        } catch (_: InterruptedException) {
        }
        workerThread = null
    }

    private fun closeTunInterface() {
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
    }

    override fun onRevoke() {
        stopProxyTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnelInternal()
        super.onDestroy()
    }

    private fun startForegroundNotification(config: ProxyConfig) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QuickProxy VPN",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Показывает статус активного прокси-подключения"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ProxyVpnService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Прокси активен (${config.protocol.label})")
            .setContentText(config.displayAddress())
            .setSmallIcon(R.drawable.ic_vpn_shield)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Отключить", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_START = "com.quickproxy.app.ACTION_START"
        const val ACTION_STOP = "com.quickproxy.app.ACTION_STOP"
        const val EXTRA_PROXY_CONFIG = "extra_proxy_config"
        private const val CHANNEL_ID = "quickproxy_vpn_channel"
        private const val NOTIFICATION_ID = 1001
        private const val TUN_MTU = 1500

        fun start(context: Context, config: ProxyConfig) {
            val intent = Intent(context, ProxyVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PROXY_CONFIG, Json.encodeToString(config))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ProxyVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
