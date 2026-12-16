package com.quickproxy.app.model

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed class ParseResult {
    data class Success(val config: ProxyConfig) : ParseResult()
    data class Error(val message: String) : ParseResult()
}

/**
 * Parses virtually any proxy string format users paste from proxy providers:
 * - socks5://user:pass@1.2.3.4:1080
 * - http://1.2.3.4:8080
 * - https://user:pass@proxy.example.com:8443
 * - 1.2.3.4:1080
 * - 1.2.3.4:1080:user:pass
 * - user:pass@1.2.3.4:1080
 * - 1.2.3.4:1080@user:pass
 * - user:pass:1.2.3.4:1080
 * - [2001:db8::1]:1080
 */
object ProxyParser {

    fun parse(rawInput: String, defaultProtocol: ProxyProtocol = ProxyProtocol.SOCKS5): ParseResult {
        val cleaned = rawInput
            .trim()
            .trim('"', '\'', '`')
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: return ParseResult.Error("Вставьте адрес прокси")

        // 1. Check for explicit scheme (socks5://, socks5h://, http://, https://)
        val schemeMatch = Regex("^([a-zA-Z0-9+.-]+)://(.+)$").matchEntire(cleaned)
        if (schemeMatch != null) {
            val rawScheme = schemeMatch.groupValues[1].lowercase()
            val protocol = when (rawScheme) {
                "socks5", "socks5h", "socks" -> ProxyProtocol.SOCKS5
                "http", "https" -> ProxyProtocol.HTTP
                else -> return ParseResult.Error("Неподдерживаемый протокол: $rawScheme (нужен HTTP/HTTPS или SOCKS5)")
            }
            val rest = schemeMatch.groupValues[2].trimEnd('/')
            return parseWithoutScheme(rest, protocol)
        }

        return parseWithoutScheme(cleaned, defaultProtocol)
    }

    private fun parseWithoutScheme(input: String, protocol: ProxyProtocol): ParseResult {
        // Handle @ syntax: either user:pass@host:port OR host:port@user:pass
        if (input.contains('@')) {
            val atIndex = input.lastIndexOf('@')
            val left = input.substring(0, atIndex)
            val right = input.substring(atIndex + 1)

            // Standard: user:pass@host:port
            val rightHostPort = parseHostPort(right)
            if (rightHostPort != null) {
                val (user, pass) = splitCredentials(left)
                return buildConfig(protocol, rightHostPort.first, rightHostPort.second, user, pass)
            }

            // Reversed provider format: host:port@user:pass
            val leftHostPort = parseHostPort(left)
            if (leftHostPort != null) {
                val (user, pass) = splitCredentials(right)
                return buildConfig(protocol, leftHostPort.first, leftHostPort.second, user, pass)
            }

            // Fallback to URI parser
            return tryUriFallback(protocol, input)
        }

        // Handle bracketed IPv6 without auth: [2001:db8::1]:1080
        if (input.startsWith("[")) {
            val hostPort = parseHostPort(input)
                ?: return ParseResult.Error("Неверный формат IPv6 адреса. Пример: [::1]:1080")
            return buildConfig(protocol, hostPort.first, hostPort.second, "", "")
        }

        // Colon-separated formats:
        // host:port
        // host:port:user:pass (password may itself contain colons)
        // user:pass:host:port
        val parts = input.split(':')
        return when {
            parts.size == 2 -> {
                val host = parts[0].trim()
                val port = parts[1].trim().toIntOrNull()
                    ?: return ParseResult.Error("Неверный порт: ${parts[1]}")
                buildConfig(protocol, host, port, "", "")
            }

            parts.size >= 4 -> {
                val portAt1 = parts[1].trim().toIntOrNull()
                val portAtLast = parts.last().trim().toIntOrNull()

                if (isValidPort(portAt1) && looksLikeHost(parts[0].trim())) {
                    // host:port:user:pass
                    val host = parts[0].trim()
                    val user = parts[2]
                    val pass = parts.drop(3).joinToString(":")
                    buildConfig(protocol, host, portAt1!!, user, pass)
                } else if (parts.size == 4 && isValidPort(portAtLast) && looksLikeHost(parts[2].trim())) {
                    // user:pass:host:port
                    buildConfig(protocol, parts[2].trim(), portAtLast!!, parts[0], parts[1])
                } else {
                    ParseResult.Error("Не удалось распознать прокси. Пример: ip:port или ip:port:login:pass")
                }
            }

            else -> ParseResult.Error("Неверный формат. Пример: 1.2.3.4:1080 или socks5://user:pass@1.2.3.4:1080")
        }
    }

    private fun tryUriFallback(protocol: ProxyProtocol, rest: String): ParseResult {
        return try {
            val uri = URI("${protocol.scheme}://$rest")
            val host = uri.host ?: return ParseResult.Error("Не удалось определить хост")
            val port = uri.port
            if (!isValidPort(port)) return ParseResult.Error("Укажите корректный порт (1–65535)")
            val (user, pass) = splitCredentials(uri.rawUserInfo.orEmpty())
            buildConfig(protocol, host, port, user, pass)
        } catch (_: Exception) {
            ParseResult.Error("Неверный формат строки прокси")
        }
    }

    private fun parseHostPort(segment: String): Pair<String, Int>? {
        val trimmed = segment.trim().substringBefore('/')
        if (trimmed.startsWith("[")) {
            val closeBracket = trimmed.indexOf(']')
            if (closeBracket <= 1) return null
            val host = trimmed.substring(1, closeBracket)
            val portPart = trimmed.substring(closeBracket + 1)
            if (!portPart.startsWith(":")) return null
            val port = portPart.substring(1).toIntOrNull() ?: return null
            return if (isValidPort(port)) host to port else null
        }

        val colonIndex = trimmed.lastIndexOf(':')
        if (colonIndex <= 0) return null
        val host = trimmed.substring(0, colonIndex).trim()
        val port = trimmed.substring(colonIndex + 1).trim().toIntOrNull() ?: return null
        if (!isValidPort(port) || !looksLikeHost(host)) return null
        return host to port
    }

    private fun splitCredentials(raw: String): Pair<String, String> {
        if (raw.isEmpty()) return "" to ""
        val colonIndex = raw.indexOf(':')
        return if (colonIndex == -1) {
            decodeSafe(raw) to ""
        } else {
            decodeSafe(raw.substring(0, colonIndex)) to decodeSafe(raw.substring(colonIndex + 1))
        }
    }

    private fun decodeSafe(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }

    private fun isValidPort(port: Int?): Boolean = port != null && port in 1..65535

    private fun looksLikeHost(host: String): Boolean {
        if (host.isBlank() || host.contains(' ')) return false
        return host.contains('.') || host.equals("localhost", ignoreCase = true) || host.contains(':')
    }

    private fun buildConfig(
        protocol: ProxyProtocol,
        host: String,
        port: Int,
        username: String,
        password: String
    ): ParseResult {
        val cleanHost = host.trim().trim('[', ']')
        if (cleanHost.isBlank()) return ParseResult.Error("Не указан IP или домен прокси")
        if (!isValidPort(port)) return ParseResult.Error("Порт должен быть от 1 до 65535")

        return ParseResult.Success(
            ProxyConfig(
                protocol = protocol,
                host = cleanHost,
                port = port,
                username = username,
                password = password
            )
        )
    }
}
