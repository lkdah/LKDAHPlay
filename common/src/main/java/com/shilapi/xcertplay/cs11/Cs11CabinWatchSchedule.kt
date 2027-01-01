package com.shilapi.xcertplay.cs11

/**
 * How often the CS11 cabin worker runs, and which reads it may skip.
 *
 * Overlay and departure checks need a lit screen. 360 return still has to notice R gear, the
 * turn signal, and close radar after the panel blanks, so that poll stays on at a slower interval.
 */
internal object Cs11CabinWatchSchedule {
    const val SCREEN_ON_INTERVAL_MILLIS = 1_000L
    const val SCREEN_OFF_INTERVAL_MILLIS = 2_000L

    fun intervalMillis(screenOn: Boolean): Long =
        if (screenOn) SCREEN_ON_INTERVAL_MILLIS else SCREEN_OFF_INTERVAL_MILLIS

    fun readOverlay(screenOn: Boolean, overlayAttached: Boolean): Boolean =
        screenOn && overlayAttached

    fun readDeparture(screenOn: Boolean): Boolean = screenOn

    fun readAvm(): Boolean = true
}
