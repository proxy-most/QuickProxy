package com.quickproxy.app.model

import kotlinx.serialization.Serializable
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

@Serializable
enum class ProxyProtocol(val scheme: String, val label: String) {
    HTTP("http", "HTTP / HTTPS"),
    SOCKS5("socks5", "SOCKS5")
}

@Serializable
data class ProxyConfig(
    val id: String = UUID.randomUUID().toString(),
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val hasAuth: Boolean
        get() = username.isNotBlank() || password.isNotBlank()

    fun displayAddress(): String {
        val formattedHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        return "$formattedHost:$port"
    }

    fun displayTitle(): String {
        return label.ifBlank { displayAddress() }
    }

    /**
     * Produces a properly URL-encoded proxy URL for tun2proxy, e.g.:
     * socks5://user:pass@1.2.3.4:1080 or http://user:pass@1.2.3.4:8080
     */
    fun toProxyUrl(): String {
        val formattedHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        val auth = if (hasAuth) {
            val encUser = URLEncoder.encode(username, StandardCharsets.UTF_8.name()).replace("+", "%20")
            val encPass = URLEncoder.encode(password, StandardCharsets.UTF_8.name()).replace("+", "%20")
            "$encUser:$encPass@"
        } else {
            ""
        }
        return "${protocol.scheme}://$auth$formattedHost:$port"
    }

    fun toShareableString(): String {
        val formattedHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        val auth = if (hasAuth) "$username:$password@" else ""
        return "${protocol.scheme}://$auth$formattedHost:$port"
    }
}
