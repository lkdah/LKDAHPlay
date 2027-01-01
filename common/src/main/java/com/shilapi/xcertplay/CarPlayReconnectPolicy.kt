package com.shilapi.xcertplay

/**
 * Reconnect after a real disconnect event: session ended, transport error, or an explicit
 * startup failure. A slow handshake is not treated as failure here. Retries keep going with
 * bounded backoff until the user leaves, the host shuts down, or wireless startup retries run out.
 */
internal object CarPlayReconnectPolicy {
    const val BASE_DELAY_MILLIS = 2_000L
    const val MAX_DELAY_MILLIS = 30_000L
    const val IAP_TUNNEL_DELAY_MILLIS = 15_000L
    const val MAX_BACKOFF_SHIFT = 4

    fun delayMillis(attempt: Int, reason: String, startupDelayMillis: Long?): Long {
        if (startupDelayMillis != null) return startupDelayMillis
        if (reason.contains("AirPlay iAP tunnel", ignoreCase = true)) return IAP_TUNNEL_DELAY_MILLIS
        val shift = attempt.coerceIn(0, MAX_BACKOFF_SHIFT)
        return (BASE_DELAY_MILLIS * (1L shl shift)).coerceAtMost(MAX_DELAY_MILLIS)
    }

    fun shouldRetry(
        owner: Boolean,
        shuttingDown: Boolean,
        userCancelled: Boolean,
        handshakeResetInProgress: Boolean,
        menuOpen: Boolean,
    ): Boolean = owner && !shuttingDown && !userCancelled && !handshakeResetInProgress && !menuOpen

    /** Connection loss stays event-based: UI close, explicit failure, or the link closing. */
    fun abandonBecauseHandshakeIsSlow(): Boolean = false
}
