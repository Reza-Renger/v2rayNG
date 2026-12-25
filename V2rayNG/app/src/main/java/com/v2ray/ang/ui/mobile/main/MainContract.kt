package com.v2ray.ang.ui.mobile.main

import android.graphics.Bitmap
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TrafficSnapshot
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.PsiphonManager
import com.v2ray.ang.handler.TwoStageManager
import java.util.UUID

/** Locale-neutral state formatted only when it reaches the main UI. */
sealed interface MainStatus {
    data object Disconnected : MainStatus
    data object Connected : MainStatus
    data object Testing : MainStatus
    data class TestProgress(val progress: String) : MainStatus
    data class ConnectionTest(val result: ConnectionTestResult) : MainStatus
}

/**
 * Main UI state
 */
data class MainUiState(
    val groups: List<GroupMapItem> = emptyList(),
    val selectedGroupId: String = "",
    val selectedGuid: String? = null,
    val isRunning: Boolean = false,
    val isTesting: Boolean = false,
    val status: MainStatus = MainStatus.Disconnected,
    val searchQuery: String = "",
    val locateTarget: LocateTarget? = null,
    val confirmRemove: Boolean = false,
    val doubleColumnDisplay: Boolean = false,
    val shareQRCodeBitmap: Bitmap? = null,
    val twoStage: TwoStageManager.State = TwoStageManager.State(),
    /** Set from the tap on Connect until the service answers. */
    val isStarting: Boolean = false,
    /** The kill switch holds all traffic because the VPN could not connect. */
    val isBlocked: Boolean = false,
    val killSwitch: Boolean = false,
    /** Result of the latest check of this session; null until a server has answered or failed. */
    val lastConnection: ConnectionTestResult? = null,
    val psiphon: PsiphonManager.State = PsiphonManager.State(),
    /** The service is up and waits for Psiphon to find a server. */
    val isPsiphonConnecting: Boolean = false,
    /** Why the last Psiphon session ended, until the next attempt. */
    val psiphonError: String? = null,
) {
    val isPsiphonActive: Boolean get() = psiphon.enabled && (isRunning || isStarting || isBlocked)

    /** Psiphon is stage 1 and the selected server stage 2. */
    val isPsiphonChained: Boolean get() = isPsiphonActive && psiphon.withServer

    /** The selected server is stage 1 and Psiphon stage 2. */
    val isPsiphonCarried: Boolean get() = isPsiphonActive && psiphon.isCarried
}

data class TrafficSample(val up: Long, val down: Long)

data class TrafficUiState(
    val snapshot: TrafficSnapshot? = null,
    val samples: List<TrafficSample> = emptyList(),
) {
    fun add(next: TrafficSnapshot): TrafficUiState {
        val history = if (snapshot?.sessionStart == next.sessionStart) samples else emptyList()
        return TrafficUiState(next, (history + TrafficSample(next.upSpeed, next.downSpeed)).takeLast(MAX_SAMPLES))
    }

    companion object {
        const val MAX_SAMPLES = 30
    }
}

/**
 * All possible user interaction intents
 */
sealed interface MainAction {
    data object Initialize : MainAction
    data object RefreshGroups : MainAction
    data object ToggleService : MainAction
    data object StopBlocking : MainAction
    data class SetKillSwitch(val enabled: Boolean) : MainAction
    data object OpenVpnSettings : MainAction
    data object TestCurrentServer : MainAction
    data object TestAllServers : MainAction
    data object TestRealAllServers : MainAction
    data object RemoveAllServers : MainAction
    data object RemoveDuplicateServers : MainAction
    data object RemoveInvalidServers : MainAction
    data object SortByTestResults : MainAction
    data object UpdateSubscriptions : MainAction
    data object ExportAll : MainAction

    data object ImportQRcode : MainAction
    data object ImportClipboard : MainAction
    data object ImportConfigLocal : MainAction
    data class ImportManually(val type: Int) : MainAction
    data object RestartService : MainAction
    data object LocateSelectedServer : MainAction

    data class SelectGroup(val groupId: String) : MainAction
    data class SelectServer(val guid: String) : MainAction
    data class EnableTwoStage(val secondGuid: String) : MainAction
    data class SetFirstStage(val guid: String) : MainAction
    data object DisableTwoStage : MainAction
    data class SetPsiphon(val enabled: Boolean) : MainAction
    data class SetPsiphonServer(val enabled: Boolean) : MainAction
    data class SetPsiphonCarrier(val enabled: Boolean) : MainAction
    data class SetPsiphonRegion(val region: String) : MainAction
    data class RemoveServer(val guid: String) : MainAction
    data class EditServer(val guid: String, val profile: ProfileItem) : MainAction
    data class Search(val query: String) : MainAction
    data class ShareQRCode(val guid: String) : MainAction
    data class ShareClipboard(val guid: String) : MainAction
    data class ShareFullContent(val guid: String) : MainAction
    data object DismissQRCodeDialog : MainAction

    data class ImportBatchConfig(val configText: String) : MainAction

    data class LocateHandled(val target: LocateTarget) : MainAction
    data class MoveServer(val groupId: String, val fromGuid: String, val toGuid: String) : MainAction
    data object Exit : MainAction
}

/**
 * Events received from background V2Ray Core and Test services
 */
sealed class MainServiceEvent {
    data object StateRunning : MainServiceEvent()
    data object StateNotRunning : MainServiceEvent()
    data object StateStartSuccess : MainServiceEvent()
    data class StateStartFailure(val message: String? = null) : MainServiceEvent()
    data object StateStopSuccess : MainServiceEvent()
    data object StateBlocked : MainServiceEvent()
    data object StatePsiphonConnecting : MainServiceEvent()
    data class MeasureDelayResult(val result: ConnectionTestResult, val requestId: String) : MainServiceEvent()
    data class MeasureDelayCancelled(val requestId: String) : MainServiceEvent()
    data class MeasureConfigSuccess(val result: RealPingResult, val requestId: String) : MainServiceEvent()
    data class MeasureConfigNotify(val progress: String, val requestId: String) : MainServiceEvent()
    data class MeasureConfigFinish(val requestId: String) : MainServiceEvent()
    data class MeasureConfigCancelled(val requestId: String) : MainServiceEvent()
    data object SubUpdateFinish : MainServiceEvent()
    data class Traffic(val snapshot: TrafficSnapshot) : MainServiceEvent()
}

/** Main-thread request ownership; a late reply must not complete a newer test. */
internal class MainTestRequests {
    data class Bulk(val id: String, val groupId: String)

    private var current: String? = null
    var bulk: Bulk? = null
        private set
    val isTesting: Boolean get() = current != null || bulk != null

    fun beginCurrent(): String = UUID.randomUUID().toString().also { current = it }

    fun completeCurrent(id: String): Boolean {
        if (id != current) return false
        current = null
        return true
    }

    fun invalidateCurrent() {
        current = null
    }

    fun beginBulk(groupId: String): Bulk = Bulk(UUID.randomUUID().toString(), groupId).also { bulk = it }

    fun completeBulk(id: String): Bulk? {
        val request = bulk?.takeIf { it.id == id } ?: return null
        bulk = null
        return request
    }

    fun cancelBulk() {
        bulk = null
    }
}
