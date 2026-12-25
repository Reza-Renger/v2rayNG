package com.v2ray.ang.dto

import android.content.Context
import com.v2ray.ang.dto.entities.ProfileEntry
import com.v2ray.ang.enums.CoreResolvedType

data class CoreConfigContext(
    val context: Context,
    val guid: String,
    val isCustom: Boolean = false,
    val routingRegion: String? = null,
    val resolvedOutbounds: List<ResolvedOutbound> = emptyList(),
    val routingDomainRules: List<RoutingDomainRule> = emptyList(),
    /** The proxy cannot carry UDP: DNS has to use TCP, and other UDP is refused at once. */
    val tcpOnly: Boolean = false,
    /** The server through which Psiphon reaches its own servers. */
    val psiphonCarrier: ProfileEntry? = null,
) {
    data class ResolvedOutbound(
        val tag: String,
        val entry: ProfileEntry,
        val resolvedEntries: List<ProfileEntry>,
        val resolvedType: CoreResolvedType,
        /** Fail instead of continuing when one hop of the chain cannot be built. */
        val requireAllHops: Boolean = false,
    )

    data class RoutingDomainRule(
        val domain: List<String>,
        val outboundTag: String,
    )
}
