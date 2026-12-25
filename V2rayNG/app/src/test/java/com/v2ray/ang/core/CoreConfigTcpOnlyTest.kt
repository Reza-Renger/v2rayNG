package com.v2ray.ang.core

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.V2rayConfig
import com.v2ray.ang.dto.V2rayConfig.DnsBean
import com.v2ray.ang.dto.V2rayConfig.RoutingBean.RulesBean
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Rules for a proxy that carries no UDP, such as Psiphon. */
class CoreConfigTcpOnlyTest {
    private fun config(vararg rules: RulesBean) = V2rayConfig(
        log = V2rayConfig.LogBean(),
        inbounds = arrayListOf(V2rayConfig.InboundBean(tag = "socks", port = 10808, protocol = "socks")),
        outbounds = arrayListOf(V2rayConfig.OutboundBean(tag = AppConfig.TAG_PROXY, protocol = "socks")),
        dns = DnsBean(servers = arrayListOf("1.1.1.1", DnsBean.ServersBean(address = "9.9.9.9", tag = AppConfig.TAG_DOMESTIC_DNS))),
        routing = V2rayConfig.RoutingBean(domainStrategy = "AsIs", rules = arrayListOf(*rules)),
    )

    @Test
    fun `DNS is answered by the core and asked over TCP`() {
        val config = config()
        CoreConfigManager.configureTcpOnly(config, "tun")

        val rule = config.routing.rules.first()
        assertEquals("dns-out", rule.outboundTag)
        assertEquals(listOf("tun"), rule.inboundTag)
        assertTrue(config.outbounds.any { it.tag == "dns-out" && it.protocol == "dns" })
        assertEquals("tcp://1.1.1.1", config.dns?.servers?.get(0))
        // Servers for direct sites are not asked through the proxy.
        assertEquals("9.9.9.9", (config.dns?.servers?.get(1) as DnsBean.ServersBean).address)
    }

    @Test
    fun `Psiphon always reaches its servers through the own server`() {
        val config = config(RulesBean(outboundTag = AppConfig.TAG_DIRECT, domain = listOf("domain:ir")))
        CoreConfigManager.configureTcpOnly(config, "socks")
        CoreConfigManager.configurePsiphonCarrier(config, V2rayConfig.OutboundBean(protocol = "vless"), 4321)

        val inbound = config.inbounds.last()
        assertEquals(4321, inbound.port)
        assertEquals(AppConfig.LOOPBACK, inbound.listen)
        val rule = config.routing.rules.first()
        assertEquals(listOf(inbound.tag), rule.inboundTag)
        assertEquals("vless", config.outbounds.single { it.tag == rule.outboundTag }.protocol)
        // Everything else still goes to Psiphon.
        assertEquals(AppConfig.TAG_PROXY, config.outbounds.first().tag)
    }

    @Test
    fun `only UDP that would go to the proxy is refused`() {
        val direct = RulesBean(outboundTag = AppConfig.TAG_DIRECT, domain = listOf("domain:ir"))
        val rest = RulesBean(outboundTag = AppConfig.TAG_PROXY, port = "0-65535")
        val config = config(direct, rest)
        CoreConfigManager.configureTcpOnly(config, "socks")

        val rules = config.routing.rules.drop(1)
        assertEquals(direct, rules[0])
        assertEquals(rest.copy(network = "udp", outboundTag = AppConfig.TAG_BLOCKED), rules[1])
        assertEquals(rest, rules[2])
        assertEquals(RulesBean(network = "udp", outboundTag = AppConfig.TAG_BLOCKED), rules[3])
    }
}
