package com.quickproxy.app.vpn

object Tun2ProxyBridge {
    const val DNS_VIRTUAL = 0
    const val DNS_OVER_TCP = 1
    const val DNS_DIRECT = 2

    private var bridgeLoaded = false
    private var loadError: String = ""

    init {
        bridgeLoaded = try {
            System.loadLibrary("tun2proxy")
            System.loadLibrary("quickproxy_bridge")
            true
        } catch (e: UnsatisfiedLinkError) {
            loadError = e.localizedMessage ?: "UnsatisfiedLinkError"
            false
        }
    }

    fun isReady(): Boolean = bridgeLoaded && isCoreAvailable()

    fun diagnosticError(): String {
        if (!bridgeLoaded) return loadError
        return getLastError()
    }

    external fun isCoreAvailable(): Boolean
    external fun getLastError(): String
    external fun nativeRun(proxyUrl: String, tunFd: Int, mtu: Int, dnsStrategy: Int): Int
    external fun nativeStop(): Int
}
