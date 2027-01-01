package com.shilapi.xcertplay.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbSoftReplugWaitTest {
    @Test
    fun waitsForTheMinimumSettleEvenIfTheAppleDeviceNeverLeft() {
        assertFalse(UsbSoftReplugWait.finished(0L, 1_200L, appleDeviceListed = true))
        assertFalse(UsbSoftReplugWait.finished(399L, 1_200L, appleDeviceListed = true))
        assertTrue(UsbSoftReplugWait.finished(400L, 1_200L, appleDeviceListed = true))
    }

    @Test
    fun keepsPollingUntilTheAppleDeviceIsListedOrTheBudgetEnds() {
        assertFalse(UsbSoftReplugWait.finished(400L, 1_200L, appleDeviceListed = false))
        assertFalse(UsbSoftReplugWait.finished(1_199L, 1_200L, appleDeviceListed = false))
        assertTrue(UsbSoftReplugWait.finished(1_200L, 1_200L, appleDeviceListed = false))
        assertTrue(UsbSoftReplugWait.finished(1_200L, 1_200L, appleDeviceListed = true))
    }
}
