package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.util.Utils
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.random.Random

/** Looks for Cloudflare addresses that answer quickly on the current network. */
object CleanIpScanner {
    const val CANDIDATES = 96
    const val PARALLEL = 12
    private const val TIMEOUT_MS = 2500
    private const val TEST_HOST = "speed.cloudflare.com"

    // https://www.cloudflare.com/ips-v4
    internal val ranges = listOf(
        "173.245.48.0/20", "103.21.244.0/22", "103.22.200.0/22", "103.31.4.0/22", "141.101.64.0/18",
        "108.162.192.0/18", "190.93.240.0/20", "188.114.96.0/20", "197.234.240.0/22", "198.41.128.0/17",
        "162.158.0.0/15", "104.16.0.0/13", "104.24.0.0/14", "172.64.0.0/13", "131.0.72.0/22",
    )

    fun randomAddresses(count: Int, random: Random = Random.Default): List<String> =
        generateSequence { randomAddress(ranges[random.nextInt(ranges.size)], random) }
            .distinct()
            .take(count)
            .toList()

    internal fun randomAddress(cidr: String, random: Random): String {
        val (address, prefix) = cidr.split('/')
        val base = address.split('.').fold(0L) { value, part -> value * 256 + part.toLong() }
        val size = 1L shl (32 - prefix.toInt())
        val value = base + random.nextLong(1, size - 1)
        return listOf(24, 16, 8, 0).joinToString(".") { (value shr it and 255).toString() }
    }

    /** Time of a complete TLS handshake, or null. An open port alone says little on a filtered network. */
    fun measure(address: String): Long? = runCatching {
        val start = System.nanoTime()
        Socket().use { socket ->
            socket.connect(InetSocketAddress(address, 443), TIMEOUT_MS)
            socket.soTimeout = TIMEOUT_MS
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            (factory.createSocket(socket, TEST_HOST, 443, true) as SSLSocket).use { it.startHandshake() }
        }
        (System.nanoTime() - start) / 1_000_000
    }.getOrNull()

    /** Only TLS over a web transport can sit behind Cloudflare. */
    fun canUseWith(profile: ProfileItem): Boolean =
        !profile.configType.isComplexType() &&
                profile.security.equals("tls", ignoreCase = true) &&
                profile.network?.lowercase() in setOf("ws", "grpc", "httpupgrade", "xhttp", "h2")

    /** A copy that dials [address] but still presents the original host name. */
    fun withAddress(profile: ProfileItem, address: String): ProfileItem {
        val original = profile.server.orEmpty()
        val name = original.takeIf { it.isNotEmpty() && !Utils.isPureIpAddress(it) }
        return profile.copy(
            subscriptionId = "",
            addedTime = System.currentTimeMillis(),
            remarks = "${profile.remarks} - $address",
            description = null,
            server = address,
            sni = profile.sni?.takeIf { it.isNotBlank() } ?: profile.host?.takeIf { it.isNotBlank() } ?: name,
            host = profile.host?.takeIf { it.isNotBlank() } ?: name,
        )
    }
}
