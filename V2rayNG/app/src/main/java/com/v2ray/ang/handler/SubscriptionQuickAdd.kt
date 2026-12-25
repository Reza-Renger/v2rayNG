package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.util.Utils
import java.net.URI

/** Adds a subscription from nothing but its link, and fetches its servers right away. */
object SubscriptionQuickAdd {

    data class Result(val name: String, val configCount: Int, val unsupportedLinks: List<String> = emptyList())

    /** The link when [text] is a single web link, or null for anything else. */
    fun findLink(text: String?): String? {
        val link = text?.trim().orEmpty()
        val isWebLink = link.startsWith("https://", ignoreCase = true) || link.startsWith("http://", ignoreCase = true)
        return link.takeIf { isWebLink && it.none(Char::isWhitespace) }
    }

    /** A link that was already added is only updated. Blocking; call it on an I/O dispatcher. */
    fun add(link: String): Result {
        val existing = MmkvManager.decodeSubscriptions().firstOrNull { it.subscription.url == link }
        val target = existing ?: SubscriptionCache(
            guid = Utils.getUuid(),
            subscription = SubscriptionItem(
                remarks = nameFor(link),
                url = link,
                autoUpdate = true,
                // The person pasted this exact link, so a plain http one is accepted too.
                allowInsecureUrl = link.startsWith("http://", ignoreCase = true),
            )
        ).also { MmkvManager.encodeSubscription(it.guid, it.subscription) }
        SettingsChangeManager.makeSetupGroupTab()
        val update = AngConfigManager.updateConfigViaSub(target)
        return Result(target.subscription.remarks, update.configCount, update.unsupportedLinks)
    }

    /** "tuic, ssr" for a message, or null when every link could be used. */
    internal fun describeUnsupported(schemes: List<String>): String? =
        schemes.distinct().take(3).joinToString(", ").ifEmpty { null }

    internal fun nameFor(link: String): String {
        val uri = runCatching { URI(Utils.fixIllegalUrl(link)) }.getOrNull()
        return uri?.fragment?.trim()?.takeIf { it.isNotEmpty() }
            ?: uri?.host?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
            ?: "Subscription"
    }
}
