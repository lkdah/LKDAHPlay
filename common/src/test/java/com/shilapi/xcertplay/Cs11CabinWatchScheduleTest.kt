package com.shilapi.xcertplay

import com.shilapi.xcertplay.cs11.Cs11CabinWatchSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Cs11CabinWatchScheduleTest {
    @Test
    fun screenOnKeepsTheOneSecondCabinPoll() {
        assertEquals(1_000L, Cs11CabinWatchSchedule.intervalMillis(screenOn = true))
        assertTrue(Cs11CabinWatchSchedule.readOverlay(screenOn = true, overlayAttached = true))
        assertTrue(Cs11CabinWatchSchedule.readDeparture(screenOn = true))
        assertTrue(Cs11CabinWatchSchedule.readAvm())
    }

    @Test
    fun overlayReadsStopWhenCarPlayIsNotShowingTheStrip() {
        assertFalse(Cs11CabinWatchSchedule.readOverlay(screenOn = true, overlayAttached = false))
    }

    @Test
    fun screenOffPausesOverlayAndDepartureButKeepsAvmWatch() {
        assertEquals(2_000L, Cs11CabinWatchSchedule.intervalMillis(screenOn = false))
        assertFalse(Cs11CabinWatchSchedule.readOverlay(screenOn = false, overlayAttached = true))
        assertFalse(Cs11CabinWatchSchedule.readDeparture(screenOn = false))
        assertTrue(Cs11CabinWatchSchedule.readAvm())
    }
}
