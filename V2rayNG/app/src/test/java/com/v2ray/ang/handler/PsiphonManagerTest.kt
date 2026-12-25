package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.util.JsonUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PsiphonManagerTest {
    private fun server(type: EConfigType, network: String? = null, alpn: String? = null) =
        ProfileItem(configType = type, remarks = "x", server = "example.com", serverPort = "443", network = network, alpn = alpn)

    @Test
    fun `servers over UDP are refused behind Psiphon`() {
        listOf(EConfigType.HYSTERIA2, EConfigType.WIREGUARD, EConfigType.MASQUE).forEach {
            assertEquals(TwoStageManager.Problem.PsiphonUdp, PsiphonManager.findProblem(server(it)))
        }
        assertEquals(TwoStageManager.Problem.PsiphonUdp, PsiphonManager.findProblem(server(EConfigType.VLESS, "kcp")))
        assertEquals(TwoStageManager.Problem.PsiphonUdp, PsiphonManager.findProblem(server(EConfigType.VLESS, "xhttp", "h3")))
        assertEquals(TwoStageManager.Problem.Unsupported, PsiphonManager.findProblem(server(EConfigType.CUSTOM)))
    }

    @Test
    fun `servers over TCP are accepted behind Psiphon`() {
        assertNull(PsiphonManager.findProblem(server(EConfigType.VLESS, "xhttp", "h2,http/1.1")))
        assertNull(PsiphonManager.findProblem(server(EConfigType.TROJAN, "ws")))
        assertNull(PsiphonManager.findProblem(server(EConfigType.SHADOWSOCKS)))
        assertTrue(PsiphonManager.carriesUdp(server(EConfigType.VLESS)))
        assertFalse(PsiphonManager.carriesUdp(server(EConfigType.SHADOWSOCKS)))
    }

    @Test
    fun `DNS servers are asked over TCP`() {
        assertEquals("tcp://1.1.1.1", PsiphonManager.toTcpDns("1.1.1.1"))
        assertEquals("tcp://8.8.8.8", PsiphonManager.toTcpDns("udp://8.8.8.8"))
        assertEquals("tcp://[2606:4700:4700::1111]", PsiphonManager.toTcpDns("2606:4700:4700::1111"))
        assertEquals("https://dns.google/dns-query", PsiphonManager.toTcpDns("https://dns.google/dns-query"))
        assertEquals("fakedns", PsiphonManager.toTcpDns("fakedns"))
    }

    @Test
    fun `state of the tunnel is read from the notices`() {
        assertEquals(1, PsiphonManager.tunnelCount("""{"data":{"count":1},"noticeType":"Tunnels","timestamp":"x"}"""))
        assertEquals(0, PsiphonManager.tunnelCount("""{"data":{"count":0},"noticeType":"Tunnels","timestamp":"x"}"""))
        assertNull(PsiphonManager.tunnelCount("""{"data":{"message":"a"},"noticeType":"Info","timestamp":"x"}"""))
        assertNull(PsiphonManager.tunnelCount("not json"))
    }

    @Test
    fun `config has the port, the country and the folder`() {
        val config = JsonUtil.parseString(PsiphonManager.createConfig("DE", 1234, "/data/psiphon"))!!
        assertEquals("DE", config.get("EgressRegion").asString)
        assertEquals(1234, config.get("LocalSocksProxyPort").asInt)
        assertEquals("/data/psiphon", config.get("DataRootDirectory").asString)
        assertFalse(config.has("UpstreamProxyURL"))

        val carried = JsonUtil.parseString(PsiphonManager.createConfig("DE", 1234, "/data/psiphon", 4321))!!
        assertEquals("socks5://127.0.0.1:4321", carried.get("UpstreamProxyURL").asString)
    }
}
