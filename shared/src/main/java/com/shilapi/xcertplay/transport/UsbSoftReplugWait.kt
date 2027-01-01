package com.shilapi.xcertplay.transport

/**
 * Soft-replug settle wait. CS11 often keeps the same USB node listed while the iPhone switches
 * configuration, so waiting for a new deviceId is the wrong signal. The wait ends when an Apple
 * device is listed and a short minimum settle has passed, or when the previous fixed budget runs out.
 */
object UsbSoftReplugWait {
    const val POLL_MILLIS = 50L
    const val MIN_SETTLE_MILLIS = 400L

    fun finished(elapsedMillis: Long, maxMillis: Long, appleDeviceListed: Boolean): Boolean {
        if (elapsedMillis >= maxMillis) return true
        return appleDeviceListed && elapsedMillis >= MIN_SETTLE_MILLIS
    }
}
