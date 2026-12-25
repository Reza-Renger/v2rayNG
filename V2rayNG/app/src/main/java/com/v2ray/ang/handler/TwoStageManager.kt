package com.v2ray.ang.handler

import androidx.annotation.StringRes
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileEntry
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType

/**
 * Two-stage connection: the phone connects to the first server, and the selected server is reached
 * through it. The selected server is always the second stage (the exit).
 */
object TwoStageManager {

    enum class Problem(@StringRes val messageRes: Int) {
        FirstMissing(R.string.gb_chain_first_missing),
        SameServer(R.string.gb_chain_same_server),
        Unsupported(R.string.gb_chain_unsupported),
        PsiphonUdp(R.string.gb_psiphon_udp),
    }

    class TwoStageException(val problem: Problem) : IllegalStateException(problem.name)

    data class State(
        val enabled: Boolean = false,
        val firstGuid: String? = null,
        val firstName: String = "",
        val lastSecondGuid: String? = null,
    )

    fun isEnabled(): Boolean = MmkvManager.decodeSettingsBool(AppConfig.PREF_TWO_STAGE_ENABLED, false)

    fun state(): State = State(
        enabled = isEnabled(),
        firstGuid = firstEntry()?.guid,
        firstName = MmkvManager.decodeSettingsString(AppConfig.PREF_TWO_STAGE_FIRST_NAME, "").orEmpty(),
        lastSecondGuid = MmkvManager.decodeSettingsString(AppConfig.PREF_TWO_STAGE_LAST_SECOND, "")
            ?.takeIf { it.isNotEmpty() },
    )

    /** The server in use stays the first stage; the newly picked one becomes the second. */
    fun enable(firstGuid: String, secondGuid: String) {
        setFirst(firstGuid)
        MmkvManager.setSelectServer(secondGuid)
        MmkvManager.encodeSettings(AppConfig.PREF_TWO_STAGE_ENABLED, true)
    }

    fun setFirst(guid: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_TWO_STAGE_FIRST_GUID, guid)
        MmkvManager.encodeSettings(
            AppConfig.PREF_TWO_STAGE_FIRST_NAME,
            MmkvManager.decodeServerConfig(guid)?.remarks.orEmpty()
        )
    }

    /** Goes back to the first server and remembers the second one for the next time. */
    fun disable() {
        MmkvManager.encodeSettings(AppConfig.PREF_TWO_STAGE_ENABLED, false)
        MmkvManager.encodeSettings(AppConfig.PREF_TWO_STAGE_LAST_SECOND, MmkvManager.getSelectServer().orEmpty())
        firstEntry()?.let { MmkvManager.setSelectServer(it.guid) }
    }

    /**
     * The first server for a real connection, or null when the feature is off.
     *
     * @throws TwoStageException when the chain can't be built. Traffic must never skip the first server silently.
     */
    fun requireFirst(secondGuid: String, second: ProfileItem): ProfileEntry? {
        if (!isEnabled()) return null
        val first = firstEntry()
        findProblem(first, secondGuid, second)?.let { throw TwoStageException(it) }
        return first
    }

    internal fun findProblem(first: ProfileEntry?, secondGuid: String, second: ProfileItem): Problem? = when {
        first == null -> Problem.FirstMissing
        first.guid == secondGuid -> Problem.SameServer
        first.profile.configType.isComplexType() || second.configType.isComplexType() -> Problem.Unsupported
        else -> null
    }

    /** An update gives every server of a subscription a new GUID, so the name is the fallback. */
    private fun firstEntry(): ProfileEntry? {
        val guid = MmkvManager.decodeSettingsString(AppConfig.PREF_TWO_STAGE_FIRST_GUID, "").orEmpty()
        if (guid.isEmpty()) return null
        MmkvManager.decodeServerConfig(guid)?.let { return ProfileEntry(guid, it) }
        val name = MmkvManager.decodeSettingsString(AppConfig.PREF_TWO_STAGE_FIRST_NAME, "").orEmpty()
        return if (name.isEmpty()) null else SettingsManager.getProfileEntryViaRemarks(name)
    }
}
