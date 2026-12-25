package com.v2ray.ang

import com.v2ray.ang.dto.TrafficSnapshot
import com.v2ray.ang.dto.entities.ProfileEntry
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.fmt.VlessFmt
import com.v2ray.ang.handler.CleanIpScanner
import com.v2ray.ang.handler.SubscriptionQuickAdd
import com.v2ray.ang.handler.TwoStageManager
import com.v2ray.ang.ui.mobile.main.TrafficUiState
import com.v2ray.ang.ui.mobile.main.component.ServerRowUiModel
import com.v2ray.ang.ui.mobile.main.component.formatDuration
import com.v2ray.ang.ui.mobile.main.component.matchesAllWords
import com.v2ray.ang.ui.mobile.main.component.quickServers
import com.v2ray.ang.util.CountryDetector
import com.v2ray.ang.util.ShareLink
import com.v2ray.ang.vm.ToolsViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class GorbeNgTest {
    private fun server(name: String, port: String = "443", type: EConfigType = EConfigType.VLESS) =
        ProfileItem(configType = type, remarks = name, server = "example.com", serverPort = port)

    private fun row(guid: String, delay: Long, port: String = "443") =
        ServerRowUiModel(guid, server(guid, port), guid, "", "VLESS", delay, "")

    @Test
    fun `country comes from the flag, the name or the code`() {
        assertEquals("DE", CountryDetector.detect("\uD83C\uDDE9\uD83C\uDDEA Fast"))
        assertEquals("NL", CountryDetector.detect("Amsterdam 2"))
        assertEquals("GB", CountryDetector.detect("UK-01"))
        assertNull(CountryDetector.detect("my server"))
        assertEquals("Fast", CountryDetector.withoutFlag("\uD83C\uDDE9\uD83C\uDDEA Fast"))
    }

    private fun vless(rest: String) = VlessFmt.parse("vless://12345678-1234-1234-1234-1234567890ab@$rest")

    @Test
    fun `links that are not valid addresses are still read`() {
        val json = requireNotNull(vless("a.example:443?type=xhttp&security=tls&extra={\"xPaddingBytes\":\"100-1000\"}#[DE] 100% off"))
        assertEquals("a.example", json.server)
        assertEquals("443", json.serverPort)
        assertEquals("[DE] 100% off", json.remarks)
        assertTrue(json.xhttpExtra.orEmpty().contains("xPaddingBytes"))

        val underscore = requireNotNull(vless("my_host.example:8443?type=tcp#a#b"))
        assertEquals("my_host.example", underscore.server)
        assertEquals("8443", underscore.serverPort)
        assertEquals("a#b", underscore.remarks)

        assertNull(vless("my_host.example:invalid?type=tcp#broken"))
    }

    @Test
    fun `a clean link is not changed`() {
        val link = "vless://id@a.example:443?type=ws&path=%2Fa%3Fed%3D2048#%F0%9F%87%A9%F0%9F%87%AA"
        assertEquals(link, ShareLink.sanitize(link))
        assertEquals("vless://id@a.example:443?a=1&b=2", ShareLink.normalizeLine("\uFEFFVLESS://id@a.example:443?a=1&amp;b=2 "))
    }

    @Test
    fun `only a single web link is a subscription`() {
        assertEquals("https://a.example/sub", SubscriptionQuickAdd.findLink("  https://a.example/sub\n"))
        assertNull(SubscriptionQuickAdd.findLink("vless://id@example.com:443"))
        assertNull(SubscriptionQuickAdd.findLink("https://a.example/1\nhttps://a.example/2"))
        assertNull(SubscriptionQuickAdd.findLink(null))
    }

    @Test
    fun `subscription name comes from the link`() {
        assertEquals("Mine", SubscriptionQuickAdd.nameFor("https://www.a.example/sub#Mine"))
        assertEquals("a.example", SubscriptionQuickAdd.nameFor("https://www.a.example/sub"))
    }

    @Test
    fun `two stages need two different simple servers`() {
        val first = ProfileEntry("1", server("first"))
        val group = server("group", type = EConfigType.POLICYGROUP)
        assertNull(TwoStageManager.findProblem(first, "2", server("second")))
        assertEquals(TwoStageManager.Problem.FirstMissing, TwoStageManager.findProblem(null, "2", server("second")))
        assertEquals(TwoStageManager.Problem.SameServer, TwoStageManager.findProblem(first, "1", server("first")))
        assertEquals(TwoStageManager.Problem.Unsupported, TwoStageManager.findProblem(first, "2", group))
    }

    @Test
    fun `chart keeps a limited history and starts again with a new session`() {
        var state = TrafficUiState()
        repeat(TrafficUiState.MAX_SAMPLES + 5) { state = state.add(TrafficSnapshot(1L, 1L, 2L, 3L, 4L)) }
        assertEquals(TrafficUiState.MAX_SAMPLES, state.samples.size)
        assertEquals(1, state.add(TrafficSnapshot(2L, 1L, 2L, 3L, 4L)).samples.size)
    }

    @Test
    fun `search needs every word and accepts Arabic letters`() {
        assertTrue(matchesAllWords("Germany Fast VLESS", "vless germany"))
        assertFalse(matchesAllWords("Germany Fast VLESS", "germany trojan"))
        assertTrue(matchesAllWords("\u062A\u0631\u06A9\u06CC\u0647", "\u062A\u0631\u0643\u064A\u0647"))
    }

    @Test
    fun `quick list has only answering servers, fastest first`() {
        val rows = listOf(row("slow", 900), row("dead", -1), row("new", 0), row("fast", 80))
        assertEquals(listOf("fast", "slow"), quickServers(rows).map { it.guid })
    }

    @Test
    fun `duration has hours, minutes and seconds`() {
        assertEquals("01:24:15", formatDuration(5055))
    }

    @Test
    fun `scanner stays inside the ranges and keeps the host name`() {
        val random = Random(1)
        repeat(200) {
            val parts = CleanIpScanner.randomAddress("104.16.0.0/13", random).split('.').map(String::toInt)
            assertEquals(104, parts[0])
            assertTrue(parts[1] in 16..23)
            assertTrue(parts.all { it in 0..255 })
        }
        val copy = CleanIpScanner.withAddress(server("mine"), "104.16.0.1")
        assertEquals("104.16.0.1", copy.server)
        assertEquals("example.com", copy.sni)
        assertEquals("example.com", copy.host)
    }

    @Test
    fun `automatic server matches exact names only`() {
        val filter = Regex(ToolsViewModel.exactNamesFilter(listOf("DE (1)", "NL|2")))
        assertTrue(filter.containsMatchIn("DE (1)"))
        assertTrue(filter.containsMatchIn("NL|2"))
        assertFalse(filter.containsMatchIn("DE (1) old"))
    }
}
