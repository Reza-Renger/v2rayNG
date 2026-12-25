package com.v2ray.ang.handler

import com.google.gson.JsonObject
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.ProfileEntry
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.enums.NetworkType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.util.JsonUtil

/**
 * Psiphon runs as its own program with a local SOCKS port. The core sees that port as an ordinary server:
 * either the only one, or the first stage in front of the selected server.
 */
object PsiphonManager {
    const val SERVER_GUID = "gorbeng-psiphon"
    const val CONNECT_TIMEOUT_SECONDS = 90

    /** Countries that Psiphon offers; an empty code lets Psiphon choose the fastest. */
    val REGIONS = listOf(
        "AT", "BE", "BR", "CA", "CH", "CZ", "DE", "DK", "ES", "FI", "FR", "GB",
        "IE", "IN", "IT", "JP", "NL", "NO", "PL", "RO", "SE", "SG", "US"
    )

    // The public values of the open source client; they are not secrets and need no contract.
    private const val PUBLIC_ID = "FFFFFFFFFFFFFFFF"
    private const val SERVER_LIST_URL = "https://s3.amazonaws.com//psiphon/web/mjr4-p23r-puwl/server_list_compressed"
    private const val SERVER_LIST_KEY =
        "MIICIDANBgkqhkiG9w0BAQEFAAOCAg0AMIICCAKCAgEAt7Ls+/39r+T6zNW7GiVpJfzq/xvL9SBH5rIFnk0RXYEYavax3WS6HOD35eTAqn8AniOwiH+DOkvgSKF2caqk/y1dfq47Pdymtwzp9ikpB1C5OfAysXzBiwVJlCdajBKvBZDerV1cMvRzCKvKwRmvDmHgphQQ7WfXIGbRbmmk6opMBh3roE42KcotLFtqp0RRwLtcBRNtCdsrVsjiI1Lqz/lH+T61sGjSjQ3CHMuZYSQJZo/KrvzgQXpkaCTdbObxHqb6/+i1qaVOfEsvjoiyzTxJADvSytVtcTjijhPEV6XskJVHE1Zgl+7rATr/pDQkw6DPCNBS1+Y6fy7GstZALQXwEDN/qhQI9kWkHijT8ns+i1vGg00Mk/6J75arLhqcodWsdeG/M/moWgqQAnlZAGVtJI1OgeF5fsPpXu4kctOfuZlGjVZXQNW34aOzm8r8S0eVZitPlbhcPiR4gT/aSMz/wd8lZlzZYsje/Jr8u/YtlwjjreZrGRmG8KMOzukV3lLmMppXFMvl4bxv6YFEmIuTsOhbLTwFgh7KYNjodLj/LsqRVfwz31PgWQFTEPICV7GCvgVlPRxnofqKSjgTWI4mxDhBpVcATvaoBl1L/6WLbFvBsoAUBItWwctO2xalKxF5szhGm8lccoc5MZr8kfE0uxMgsxz4er68iCID+rsCAQM="

    // Psiphon carries TCP only.
    private val udpProtocols =
        setOf(EConfigType.HYSTERIA2, EConfigType.HYSTERIA, EConfigType.WIREGUARD, EConfigType.MASQUE)
    private val udpNetworks = setOf(NetworkType.KCP.type, NetworkType.HYSTERIA.type, NetworkType.MASQUE.type)

    // These pack UDP into their own TCP connection.
    private val udpOverTcpProtocols = setOf(EConfigType.VLESS, EConfigType.VMESS, EConfigType.TROJAN)

    data class State(
        val enabled: Boolean = false,
        val withServer: Boolean = false,
        /** The choice to reach Psiphon through the selected server. */
        val viaServer: Boolean = true,
        /** The selected server can carry Psiphon. */
        val canUseServer: Boolean = false,
        val region: String = "",
    ) {
        /** Psiphon is reached through the selected server. */
        val isCarried: Boolean get() = !withServer && viaServer && canUseServer
    }

    /** The local SOCKS port of the running session; known only in the process of the service. */
    @Volatile
    var port = 0

    /** The local SOCKS port of the core that leads to the selected server, for [carrier]. */
    @Volatile
    var carrierPort = 0

    fun state() = State(
        viaServer = MmkvManager.decodeSettingsBool(AppConfig.PREF_PSIPHON_VIA_SERVER, true),
        canUseServer = selectedCarrier() != null,
        enabled = isEnabled(),
        withServer = MmkvManager.decodeSettingsBool(AppConfig.PREF_PSIPHON_WITH_SERVER, false),
        region = region(),
    )

    fun isEnabled(): Boolean = MmkvManager.decodeSettingsBool(AppConfig.PREF_PSIPHON_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_PSIPHON_ENABLED, enabled)
    }

    fun setWithServer(withServer: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_PSIPHON_WITH_SERVER, withServer)
    }

    fun setViaServer(viaServer: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_PSIPHON_VIA_SERVER, viaServer)
    }

    /**
     * The selected server when Psiphon has to be reached through it. Many networks block the servers of
     * Psiphon, or let them connect and then carry nothing; the own server gets past that.
     */
    fun carrier(): ProfileEntry? =
        if (isAlone() && MmkvManager.decodeSettingsBool(AppConfig.PREF_PSIPHON_VIA_SERVER, true)) selectedCarrier() else null

    private fun selectedCarrier(): ProfileEntry? {
        val guid = MmkvManager.getSelectServer()?.takeIf { it.isNotEmpty() } ?: return null
        val server = MmkvManager.decodeServerConfig(guid) ?: return null
        return if (server.configType.isComplexType()) null else ProfileEntry(guid, server)
    }

    fun region(): String = MmkvManager.decodeSettingsString(AppConfig.PREF_PSIPHON_REGION, "").orEmpty()

    fun setRegion(region: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_PSIPHON_REGION, region)
    }

    /** Without any server of the user there is nothing to put behind Psiphon. */
    fun isAlone(): Boolean = isEnabled() &&
            (!MmkvManager.decodeSettingsBool(AppConfig.PREF_PSIPHON_WITH_SERVER, false) ||
                    MmkvManager.getSelectServer()?.let { MmkvManager.decodeServerConfig(it) } == null)

    fun createServer(name: String = "Psiphon") = ProfileItem(
        configType = EConfigType.SOCKS,
        remarks = name,
        server = AppConfig.LOOPBACK,
        serverPort = port.toString(),
    )

    /**
     * Psiphon as the first stage in front of [exit].
     *
     * @throws TwoStageManager.TwoStageException when that server cannot be reached through Psiphon.
     */
    fun requireEntry(exit: ProfileItem): ProfileEntry {
        findProblem(exit)?.let { throw TwoStageManager.TwoStageException(it) }
        return ProfileEntry(SERVER_GUID, createServer())
    }

    internal fun findProblem(exit: ProfileItem): TwoStageManager.Problem? = when {
        exit.configType.isComplexType() -> TwoStageManager.Problem.Unsupported
        needsUdp(exit) -> TwoStageManager.Problem.PsiphonUdp
        else -> null
    }

    /** Servers that are reached over UDP cannot be placed behind Psiphon. */
    internal fun needsUdp(server: ProfileItem): Boolean =
        server.configType in udpProtocols || server.network in udpNetworks ||
                server.network == NetworkType.XHTTP.type && server.alpn?.trim() == "h3"

    /** Whether apps can use UDP through this server although Psiphon in front of it carries only TCP. */
    internal fun carriesUdp(server: ProfileItem): Boolean = server.configType in udpOverTcpProtocols

    /** The same DNS server over TCP, because questions over UDP would never be answered. */
    internal fun toTcpDns(address: String): String = when {
        address.startsWith("udp://") -> "tcp://" + address.removePrefix("udp://")
        address.startsWith("quic://") || address.startsWith("h3://") -> "tcp://1.1.1.1"
        "://" in address || address == "localhost" || address == "fakedns" -> address
        address.count { it == ':' } > 1 && !address.startsWith("[") -> "tcp://[$address]"
        else -> "tcp://$address"
    }

    /** @param upstreamPort Local SOCKS port through which Psiphon reaches its servers; 0 for a direct connection. */
    fun createConfig(region: String, port: Int, folder: String, upstreamPort: Int = 0): String = JsonObject().apply {
        addProperty("PropagationChannelId", PUBLIC_ID)
        addProperty("SponsorId", PUBLIC_ID)
        addProperty("ClientVersion", "1")
        addProperty("EgressRegion", region)
        addProperty("LocalSocksProxyPort", port)
        addProperty("DisableLocalHTTPProxy", true)
        addProperty("DataRootDirectory", folder)
        addProperty("RemoteServerListUrl", SERVER_LIST_URL)
        addProperty("RemoteServerListDownloadFilename", "remote_server_list")
        addProperty("RemoteServerListSignaturePublicKey", SERVER_LIST_KEY)
        // Goes on trying; the app decides when to give up.
        addProperty("EstablishTunnelTimeoutSeconds", 0)
        addProperty("EmitDiagnosticNotices", false)
        if (upstreamPort > 0) addProperty("UpstreamProxyURL", "socks5://${AppConfig.LOOPBACK}:$upstreamPort")
    }.toString()

    /** Psiphon reports its state as one JSON object per line. Returns the type and the data of a notice. */
    internal fun parseNotice(line: String): Pair<String, JsonObject?>? {
        if (!line.startsWith("{")) return null
        val notice = JsonUtil.parseString(line) ?: return null
        val type = notice.get("noticeType")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        return type to notice.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
    }

    /** The number of open tunnels when [line] reports it, otherwise null. */
    internal fun tunnelCount(line: String): Int? =
        parseNotice(line)?.takeIf { it.first == "Tunnels" }?.second?.get("count")?.asInt
}
