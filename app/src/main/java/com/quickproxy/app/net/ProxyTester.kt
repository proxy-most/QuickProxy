package com.quickproxy.app.net

import android.util.Base64
import com.quickproxy.app.model.ProxyConfig
import com.quickproxy.app.model.ProxyProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

sealed class ProxyTestResult {
    data class Success(
        val latencyMs: Long,
        val details: String,
        val detectedProtocol: ProxyProtocol
    ) : ProxyTestResult()

    data class Failure(val reason: String) : ProxyTestResult()
}

/**
 * Verifies proxy reachability and credentials directly via SOCKS5 handshake
 * or HTTP CONNECT before starting the VPN tunnel, with automatic protocol detection.
 */
object ProxyTester {
    private const val TIMEOUT_MS = 5000

    suspend fun testWithAutoDetect(config: ProxyConfig): ProxyTestResult = withContext(Dispatchers.IO) {
        val primary = testSingle(config)
        if (primary is ProxyTestResult.Success) {
            return@withContext primary
        }

        // Try the alternative protocol automatically in case user pasted ip:port without scheme
        val altProtocol = if (config.protocol == ProxyProtocol.HTTP) {
            ProxyProtocol.SOCKS5
        } else {
            ProxyProtocol.HTTP
        }
        val secondary = testSingle(config.copy(protocol = altProtocol))
        if (secondary is ProxyTestResult.Success) {
            return@withContext secondary.copy(
                details = "Автоопределён ${altProtocol.label} • ${secondary.latencyMs} мс"
            )
        }

        primary
    }

    private fun testSingle(config: ProxyConfig): ProxyTestResult {
        val startTime = System.currentTimeMillis()
        return try {
            when (config.protocol) {
                ProxyProtocol.SOCKS5 -> testSocks5(config, startTime)
                ProxyProtocol.HTTP -> testHttp(config, startTime)
            }
        } catch (_: java.net.SocketTimeoutException) {
            ProxyTestResult.Failure("Таймаут подключения (${TIMEOUT_MS / 1000} с)")
        } catch (_: java.net.UnknownHostException) {
            ProxyTestResult.Failure("Не удалось найти хост: ${config.host}")
        } catch (_: java.net.ConnectException) {
            ProxyTestResult.Failure("Соединение отклонено (${config.displayAddress()})")
        } catch (e: Exception) {
            ProxyTestResult.Failure(e.localizedMessage ?: "Ошибка подключения")
        }
    }

    private fun testSocks5(config: ProxyConfig, startTime: Long): ProxyTestResult {
        Socket().use { socket ->
            socket.soTimeout = TIMEOUT_MS
            socket.connect(InetSocketAddress(config.host, config.port), TIMEOUT_MS)

            val output = socket.getOutputStream()
            val input = socket.getInputStream()

            val methods = if (config.hasAuth) byteArrayOf(0x05, 0x02, 0x00, 0x02) else byteArrayOf(0x05, 0x01, 0x00)
            output.write(methods)
            output.flush()

            val ver = input.read()
            val method = input.read()
            if (ver != 0x05) {
                return ProxyTestResult.Failure("Сервер не ответил как SOCKS5")
            }
            if (method == 0xFF) {
                return ProxyTestResult.Failure(
                    if (config.hasAuth) "Метод авторизации отклонён сервером"
                    else "Прокси требует логин и пароль"
                )
            }

            if (method == 0x02) {
                val userBytes = config.username.toByteArray(StandardCharsets.UTF_8)
                val passBytes = config.password.toByteArray(StandardCharsets.UTF_8)
                if (userBytes.size > 255 || passBytes.size > 255) {
                    return ProxyTestResult.Failure("Логин или пароль слишком длинные для SOCKS5")
                }
                val authPacket = ByteArray(3 + userBytes.size + passBytes.size)
                authPacket[0] = 0x01
                authPacket[1] = userBytes.size.toByte()
                System.arraycopy(userBytes, 0, authPacket, 2, userBytes.size)
                authPacket[2 + userBytes.size] = passBytes.size.toByte()
                System.arraycopy(passBytes, 0, authPacket, 3 + userBytes.size, passBytes.size)

                output.write(authPacket)
                output.flush()

                val authVer = input.read()
                val authStatus = input.read()
                if (authVer != 0x01 || authStatus != 0x00) {
                    return ProxyTestResult.Failure("Неверный логин или пароль SOCKS5")
                }
            }

            val latency = System.currentTimeMillis() - startTime
            return ProxyTestResult.Success(latency, "SOCKS5 работает • $latency мс", ProxyProtocol.SOCKS5)
        }
    }

    private fun testHttp(config: ProxyConfig, startTime: Long): ProxyTestResult {
        Socket().use { s ->
            s.soTimeout = TIMEOUT_MS
            s.connect(InetSocketAddress(config.host, config.port), TIMEOUT_MS)
            val out = s.getOutputStream()
            val req = buildString {
                append("CONNECT connectivitycheck.gstatic.com:443 HTTP/1.1\r\n")
                append("Host: connectivitycheck.gstatic.com:443\r\n")
                if (config.hasAuth) {
                    val creds = "${config.username}:${config.password}"
                    val encoded = Base64.encodeToString(
                        creds.toByteArray(StandardCharsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    append("Proxy-Authorization: Basic $encoded\r\n")
                }
                append("Proxy-Connection: Keep-Alive\r\n\r\n")
            }
            out.write(req.toByteArray(StandardCharsets.UTF_8))
            out.flush()

            val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
            val statusLine = reader.readLine()
                ?: return ProxyTestResult.Failure("Пустой ответ от HTTP-прокси")

            val latency = System.currentTimeMillis() - startTime
            return when {
                statusLine.contains(" 200 ") ->
                    ProxyTestResult.Success(latency, "HTTP / HTTPS работает • $latency мс", ProxyProtocol.HTTP)
                statusLine.contains(" 407 ") ->
                    ProxyTestResult.Failure("Требуется или неверный логин/пароль (HTTP 407)")
                statusLine.contains(" 403 ") ->
                    ProxyTestResult.Failure("Доступ запрещён прокси-сервером (HTTP 403)")
                else ->
                    ProxyTestResult.Failure("Ответ прокси: $statusLine")
            }
        }
    }
}
