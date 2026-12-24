package com.v2ray.ang.vm

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.BalancerStrategyType
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.handler.CleanIpScanner
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.TwoStageManager
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class ToolsViewModel(application: Application) : BaseViewModel(application) {

    data class CleanIp(val address: String, val millis: Long)

    data class ToolsState(
        val isScanning: Boolean = false,
        val scanned: Int = 0,
        val cleanIps: List<CleanIp> = emptyList(),
        val isMeasuring: Boolean = false,
        val downloadSpeed: Long? = null,
        val uploadSpeed: Long? = null,
        val speedFailed: Boolean = false,
    )

    private val _state = MutableStateFlow(ToolsState())
    val state: StateFlow<ToolsState> = _state.asStateFlow()
    private var scanJob: Job? = null
    private var speedJob: Job? = null

    fun toggleScan() {
        if (_state.value.isScanning) {
            scanJob?.cancel()
            _state.update { it.copy(isScanning = false) }
            return
        }
        _state.update { it.copy(isScanning = true, scanned = 0, cleanIps = emptyList()) }
        scanJob = viewModelScope.launch {
            val limit = Semaphore(CleanIpScanner.PARALLEL)
            CleanIpScanner.randomAddresses(CleanIpScanner.CANDIDATES).map { address ->
                async(Dispatchers.IO) {
                    limit.withPermit {
                        ensureActive()
                        val millis = CleanIpScanner.measure(address)
                        ensureActive()
                        _state.update { current ->
                            current.copy(
                                scanned = current.scanned + 1,
                                cleanIps = if (millis == null) current.cleanIps
                                else (current.cleanIps + CleanIp(address, millis)).sortedBy { it.millis }.take(MAX_RESULTS)
                            )
                        }
                    }
                }
            }.awaitAll()
            _state.update { it.copy(isScanning = false) }
        }
    }

    /** Saves a copy of the selected server with the clean address; the original is not touched. */
    fun useAddress(address: String) {
        launchLoading {
            val saved = withContext(Dispatchers.IO) {
                val guid = MmkvManager.getSelectServer() ?: return@withContext false
                val profile = MmkvManager.decodeServerConfig(guid) ?: return@withContext false
                if (!CleanIpScanner.canUseWith(profile)) return@withContext false
                val copy = MmkvManager.encodeServerConfig("", CleanIpScanner.withAddress(profile, address))
                MmkvManager.setSelectServer(copy)
                true
            }
            if (saved) {
                onServersChanged()
                toastSuccess(R.string.gb_scan_saved)
            } else {
                toastError(R.string.gb_scan_not_usable)
            }
        }
    }

    /** Runs through the local port of the core, so it measures the server and not the phone's own line. */
    fun measureSpeed() {
        if (_state.value.isMeasuring) return
        _state.update { it.copy(isMeasuring = true, downloadSpeed = null, uploadSpeed = null, speedFailed = false) }
        speedJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val client = proxyClient()
                    val down = download(client)
                    _state.update { it.copy(downloadSpeed = down) }
                    val up = upload(client)
                    _state.update { it.copy(uploadSpeed = up) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Speed test failed", e)
                _state.update { it.copy(speedFailed = true) }
            } finally {
                _state.update { it.copy(isMeasuring = false) }
            }
        }
    }

    private fun proxyClient(): OkHttpClient {
        val user = SettingsManager.getSocksUsername()
        val password = SettingsManager.getSocksPassword()
        return OkHttpClient.Builder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(AppConfig.LOOPBACK, SettingsManager.getHttpPort())))
            .proxyAuthenticator { _, response ->
                if (user.isNullOrBlank() || password.isNullOrBlank() ||
                    response.request.header("Proxy-Authorization") != null
                ) {
                    null
                } else {
                    response.request.newBuilder()
                        .header("Proxy-Authorization", Credentials.basic(user, password))
                        .build()
                }
            }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun download(client: OkHttpClient): Long {
        val context = coroutineContext
        val request = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=$DOWNLOAD_BYTES").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Unexpected code ${response.code}")
            val input = response.body?.byteStream() ?: throw IOException("Empty answer")
            val buffer = ByteArray(32 * 1024)
            var total = 0L
            val start = System.nanoTime()
            while (true) {
                context.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                total += read
            }
            return perSecond(total, start)
        }
    }

    private fun upload(client: OkHttpClient): Long {
        val request = Request.Builder()
            .url("https://speed.cloudflare.com/__up")
            .post(ByteArray(UPLOAD_BYTES).toRequestBody())
            .build()
        val start = System.nanoTime()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Unexpected code ${response.code}")
        }
        return perSecond(UPLOAD_BYTES.toLong(), start)
    }

    private fun perSecond(bytes: Long, startNanos: Long): Long =
        (bytes / ((System.nanoTime() - startNanos).coerceAtLeast(1L) / 1_000_000_000.0)).toLong()

    /** One entry that always uses the fastest of the best tested servers and leaves the ones that fail. */
    fun createAutomaticServer() {
        launchLoading {
            val count = withContext(Dispatchers.IO) {
                val servers = MmkvManager.decodeAllServerList().mapNotNull { guid ->
                    val delay = MmkvManager.decodeServerAffiliationInfo(guid)?.testDelayMillis ?: 0L
                    val profile = if (delay > 0L) MmkvManager.decodeServerConfig(guid) else null
                    profile?.takeIf { !it.configType.isComplexType() }?.let { delay to it.remarks }
                }
                val names = servers.sortedBy { it.first }.map { it.second }.distinct().take(AUTOMATIC_SERVERS)
                if (names.size < 2) return@withContext 0
                val title = getString(R.string.gb_auto_server_name)
                val existing = SettingsManager.getProfileEntryViaRemarks(title)
                    ?.takeIf { it.profile.configType == EConfigType.POLICYGROUP }
                val group = existing?.profile ?: ProfileItem.create(EConfigType.POLICYGROUP)
                group.remarks = title
                group.description = names.joinToString(", ")
                group.policyGroupType = BalancerStrategyType.LEAST_PING.policyGroupTypeValue
                group.policyGroupSubscriptionId = ""
                group.policyGroupFilter = exactNamesFilter(names)
                // A group of servers can't be one of the two stages.
                if (TwoStageManager.isEnabled()) TwoStageManager.disable()
                MmkvManager.setSelectServer(MmkvManager.encodeServerConfig(existing?.guid.orEmpty(), group))
                names.size
            }
            if (count == 0) {
                toastError(R.string.gb_auto_need_test)
            } else {
                onServersChanged()
                toastSuccess(getString(R.string.gb_auto_created, count))
            }
        }
    }

    private fun onServersChanged() {
        SettingsChangeManager.makeSetupGroupTab()
        SettingsChangeManager.makeRestartService()
    }

    override fun onCleared() {
        scanJob?.cancel()
        speedJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val MAX_RESULTS = 10
        const val AUTOMATIC_SERVERS = 8
        const val DOWNLOAD_BYTES = 10_000_000
        const val UPLOAD_BYTES = 3_000_000

        internal fun exactNamesFilter(names: List<String>): String =
            names.joinToString(separator = "|", prefix = "^(?:", postfix = ")$") { Regex.escape(it) }
    }
}
