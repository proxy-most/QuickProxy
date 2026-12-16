package com.quickproxy.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyParserTest {

    @Test
    fun parsesFullSocks5Url() {
        val result = ProxyParser.parse("socks5://alice:s3cr3t@185.10.20.30:1080")
        assertTrue(result is ParseResult.Success)
        val cfg = (result as ParseResult.Success).config
        assertEquals(ProxyProtocol.SOCKS5, cfg.protocol)
        assertEquals("185.10.20.30", cfg.host)
        assertEquals(1080, cfg.port)
        assertEquals("alice", cfg.username)
        assertEquals("s3cr3t", cfg.password)
    }

    @Test
    fun parsesHostPortUserPassFormat() {
        val result = ProxyParser.parse("45.12.34.56:8000:myuser:mypass", ProxyProtocol.HTTP)
        assertTrue(result is ParseResult.Success)
        val cfg = (result as ParseResult.Success).config
        assertEquals(ProxyProtocol.HTTP, cfg.protocol)
        assertEquals("45.12.34.56", cfg.host)
        assertEquals(8000, cfg.port)
        assertEquals("myuser", cfg.username)
        assertEquals("mypass", cfg.password)
    }

    @Test
    fun parsesUserPassAtHostPortFormat() {
        val result = ProxyParser.parse("bob:pass123@proxy.example.com:3128")
        assertTrue(result is ParseResult.Success)
        val cfg = (result as ParseResult.Success).config
        assertEquals("proxy.example.com", cfg.host)
        assertEquals(3128, cfg.port)
        assertEquals("bob", cfg.username)
        assertEquals("pass123", cfg.password)
    }

    @Test
    fun parsesSimpleHostPort() {
        val result = ProxyParser.parse("192.168.1.50:1080")
        assertTrue(result is ParseResult.Success)
        val cfg = (result as ParseResult.Success).config
        assertEquals("192.168.1.50", cfg.host)
        assertEquals(1080, cfg.port)
        assertEquals("", cfg.username)
        assertEquals("", cfg.password)
    }
}
