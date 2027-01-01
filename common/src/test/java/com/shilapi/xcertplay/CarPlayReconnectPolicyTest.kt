package com.shilapi.xcertplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarPlayReconnectPolicyTest {
    @Test
    fun backoffDoublesUntilTheThirtySecondCap() {
        assertEquals(
            listOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L),
            List(6) { CarPlayReconnectPolicy.delayMillis(it, "AirPlay session ended", null) },
        )
    }

    @Test
    fun iapTunnelKeepsItsOwnDelayAndStartupDelayWins() {
        assertEquals(
            15_000L,
            CarPlayReconnectPolicy.delayMillis(0, "AirPlay iAP tunnel lost", null),
        )
        assertEquals(
            8_000L,
            CarPlayReconnectPolicy.delayMillis(0, "AirPlay session ended", 8_000L),
        )
    }

    @Test
    fun retriesStopOnlyOnExplicitCloseCancelOrHostReset() {
        assertTrue(
            CarPlayReconnectPolicy.shouldRetry(
                owner = true,
                shuttingDown = false,
                userCancelled = false,
                handshakeResetInProgress = false,
                menuOpen = false,
            ),
        )
        assertFalse(
            CarPlayReconnectPolicy.shouldRetry(
                owner = true,
                shuttingDown = true,
                userCancelled = false,
                handshakeResetInProgress = false,
                menuOpen = false,
            ),
        )
        assertFalse(
            CarPlayReconnectPolicy.shouldRetry(
                owner = true,
                shuttingDown = false,
                userCancelled = true,
                handshakeResetInProgress = false,
                menuOpen = false,
            ),
        )
        assertFalse(
            CarPlayReconnectPolicy.shouldRetry(
                owner = false,
                shuttingDown = false,
                userCancelled = false,
                handshakeResetInProgress = false,
                menuOpen = false,
            ),
        )
        assertFalse(CarPlayReconnectPolicy.abandonBecauseHandshakeIsSlow())
    }
}
