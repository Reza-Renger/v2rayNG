package com.v2ray.ang.dto

import java.io.Serializable

/** Traffic of the running session, sent from the daemon to the UI process. */
data class TrafficSnapshot(
    /** [android.os.SystemClock.elapsedRealtime] at the start of the session. */
    val sessionStart: Long,
    val upSpeed: Long = 0L,
    val downSpeed: Long = 0L,
    val upTotal: Long = 0L,
    val downTotal: Long = 0L,
) : Serializable
