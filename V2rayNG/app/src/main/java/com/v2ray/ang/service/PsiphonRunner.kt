package com.v2ray.ang.service

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.PsiphonManager
import com.v2ray.ang.util.LogUtil
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

/**
 * One session of the official Psiphon client (psiphon-tunnel-core), which is packed as a native executable.
 *
 * Callbacks come from the thread of this session and stop as soon as [stop] was called.
 *
 * @param upstreamPort Local SOCKS port that leads to the server of the user; 0 for a direct connection.
 * @param previous The session before this one. Both use the same data folder, so it has to end first.
 */
class PsiphonRunner(
    private val context: Context,
    private val port: Int,
    private val region: String,
    private val upstreamPort: Int,
    private var previous: PsiphonRunner?,
    private val onConnected: (PsiphonRunner, Boolean) -> Unit,
    private val onFailed: (PsiphonRunner, Int) -> Unit,
) {
    private val lock = Any()
    private var process: Process? = null

    @Volatile
    private var isStopped = false

    @Volatile
    var isConnected = false
        private set

    fun start() {
        thread(name = "psiphon", isDaemon = true) {
            try {
                run()
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Psiphon: Failed to run", e)
                fail(R.string.gb_psiphon_stopped)
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            isStopped = true
            isConnected = false
            process?.destroy()
        }
    }

    private fun run() {
        previous?.awaitExit()
        previous = null
        val program = File(context.applicationInfo.nativeLibraryDir, PROGRAM)
        if (!program.exists()) {
            LogUtil.e(AppConfig.TAG, "Psiphon: $PROGRAM is missing")
            fail(R.string.gb_psiphon_missing)
            return
        }
        val folder = File(context.filesDir, "psiphon").apply { mkdirs() }
        val config = File(folder, "config.json")
        config.writeText(PsiphonManager.createConfig(region, port, folder.absolutePath, upstreamPort))

        while (!isStopped) {
            val wasConnected = runOnce(listOf(program.absolutePath, "-config", config.absolutePath), folder)
            if (isStopped) return
            if (!wasConnected) {
                fail(R.string.gb_psiphon_stopped)
                return
            }
            // Android may end programs in the background. The session itself goes on.
            report(false)
            Thread.sleep(RESTART_DELAY_MS)
        }
    }

    /** @return True if a tunnel was open at some time before the program ended. */
    private fun runOnce(command: List<String>, folder: File): Boolean {
        val current = synchronized(lock) {
            if (isStopped) return false
            ProcessBuilder(command)
                .directory(folder)
                .redirectErrorStream(true)
                .apply {
                    environment()["HOME"] = folder.absolutePath
                    environment()["TMPDIR"] = context.cacheDir.absolutePath
                }
                .start()
                .also { process = it }
        }
        LogUtil.i(AppConfig.TAG, "Psiphon: Started")
        var wasConnected = false
        try {
            current.inputStream.bufferedReader().forEachLine { line ->
                val notice = PsiphonManager.parseNotice(line)
                if (notice?.first !in HIDDEN_NOTICES) {
                    val text = if (notice == null) line else "${notice.first} ${notice.second}"
                    LogUtil.i(AppConfig.TAG, "Psiphon: $text")
                }
                PsiphonManager.tunnelCount(line)?.let { count ->
                    if (count > 0) wasConnected = true
                    report(count > 0)
                }
            }
        } catch (e: IOException) {
            // The usual end of the output when the program is stopped.
            LogUtil.d(AppConfig.TAG, "Psiphon: Output closed: ${e.message}")
        }
        LogUtil.i(AppConfig.TAG, "Psiphon: Ended with code ${current.waitFor()}")
        return wasConnected
    }

    private fun report(connected: Boolean) {
        synchronized(lock) {
            if (isStopped || isConnected == connected) return
            isConnected = connected
        }
        onConnected(this, connected)
    }

    private fun fail(@StringRes message: Int) {
        if (!isStopped) onFailed(this, message)
    }

    private fun awaitExit() {
        val old = synchronized(lock) { process } ?: return
        val end = System.currentTimeMillis() + EXIT_TIMEOUT_MS
        while (isAlive(old)) {
            if (System.currentTimeMillis() > end) {
                LogUtil.w(AppConfig.TAG, "Psiphon: The old program does not end")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) old.destroyForcibly().waitFor()
                return
            }
            Thread.sleep(100)
        }
    }

    // Process.isAlive needs Android 8.
    private fun isAlive(process: Process): Boolean = try {
        process.exitValue()
        false
    } catch (_: IllegalThreadStateException) {
        true
    }

    private companion object {
        /** Named like a library, so Android unpacks it into a folder that programs can be started from. */
        const val PROGRAM = "libpsiphon.so"
        const val EXIT_TIMEOUT_MS = 4_000L
        const val RESTART_DELAY_MS = 1_000L
        val HIDDEN_NOTICES = setOf("Homepage", "BytesTransferred", "AvailableEgressRegions", "ServerTimestamp")
    }
}
