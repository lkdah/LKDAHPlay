package com.shilapi.xcertplay

import com.shilapi.xcertplay.cs11.Cs11AvmReturn
import com.shilapi.xcertplay.cs11.Cs11ClimateMap
import com.shilapi.xcertplay.cs11.Cs11DepartureCheck
import com.shilapi.xcertplay.cs11.Cs11DepartureState
import com.shilapi.xcertplay.cs11.Cs11DriveStatus
import com.shilapi.xcertplay.cs11.Cs11DriveWarnings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Cs11DriveFeaturesTest {
    @Test
    fun overlayHighlightsDoorTireAndFuelWithoutHidingTheNumbers() {
        val status = Cs11DriveStatus(
            available = true,
            speedKmh = 42.0,
            gear = 3,
            fuelLitres = 6.0,
            fuelFullLitres = 50.0,
            fuelLowFlag = false,
            tiresKpa = listOf(102.0, 230.0, 228.0, 226.0),
            tireMonitor = listOf(0, 0, 0, 0),
            doorsOpen = listOf("主驾车门"),
        )
        val overlay = Cs11DriveWarnings.overlay(status)
        assertEquals("42 km/h  D", overlay.speedLine)
        assertEquals("油 6.0 / 50 L", overlay.fuelLine)
        assertEquals("胎 102 230 228 226", overlay.tireLine)
        assertTrue(overlay.doorOpen)
        assertTrue(overlay.tireLow)
        assertTrue(overlay.fuelLow)
        assertEquals("主驾车门开 · 胎压偏低 · 油量偏低", overlay.warningLine)
    }

    @Test
    fun overlayStaysQuietWhenDoorsTiresAndFuelLookNormal() {
        val overlay = Cs11DriveWarnings.overlay(
            Cs11DriveStatus(
                available = true,
                speedKmh = 0.0,
                gear = 0,
                fuelLitres = 21.0,
                fuelFullLitres = 50.0,
                fuelLowFlag = false,
                tiresKpa = listOf(230.0, 230.0, 230.0, 230.0),
                tireMonitor = listOf(0, 0, 0, 0),
                doorsOpen = emptyList(),
            ),
        )
        assertFalse(overlay.doorOpen)
        assertFalse(overlay.tireLow)
        assertFalse(overlay.fuelLow)
        assertNull(overlay.warningLine)
        assertEquals("P", overlay.speedLine.substringAfter("  "))
    }

    @Test
    fun tireMonitorFlagCountsAsLowEvenIfPressureLooksFine() {
        assertTrue(Cs11DriveWarnings.tireLow(230.0, 1))
        assertFalse(Cs11DriveWarnings.tireLow(230.0, 0))
        assertTrue(Cs11DriveWarnings.tireLow(102.0, 0))
    }

    @Test
    fun avmReturnLatchWakesOnReverseAndReturnsWhenTheReasonEnds() {
        val reverse = Cs11AvmReturn.wakeReason(1, 0, 0, true, true, true)
        assertEquals("R 档", reverse)
        val woke = Cs11AvmReturn.decide(latched = false, lastWakeReason = null, currentReason = reverse)
        assertTrue(woke.shouldWake)
        assertTrue(woke.latched)
        assertFalse(woke.shouldReturn)

        val held = Cs11AvmReturn.decide(latched = true, lastWakeReason = "R 档", currentReason = "R 档")
        assertFalse(held.shouldWake)
        assertFalse(held.shouldReturn)

        val turned = Cs11AvmReturn.decide(latched = true, lastWakeReason = "R 档", currentReason = "转向灯")
        assertTrue(turned.shouldWake)
        assertFalse(turned.shouldReturn)

        val ended = Cs11AvmReturn.decide(latched = true, lastWakeReason = "转向灯", currentReason = null)
        assertTrue(ended.shouldReturn)
        assertFalse(ended.latched)
    }

    @Test
    fun avmDoesNotReturnWhenNothingWasLatched() {
        val idle = Cs11AvmReturn.decide(latched = false, lastWakeReason = null, currentReason = null)
        assertFalse(idle.shouldReturn)
        assertFalse(idle.shouldWake)
        assertNull(Cs11AvmReturn.wakeReason(0, 0, 0, true, true, true))
        assertEquals("雷达 25cm", Cs11AvmReturn.wakeReason(0, 0, 25, true, true, true))
        assertNull(Cs11AvmReturn.wakeReason(1, 1, 10, false, false, false))
    }

    @Test
    fun departureCheckOnlyFiresInParkWithAnOpenDoor() {
        val parkedClosed = departure(gear = 0, driverDoor = 2)
        assertFalse(Cs11DepartureCheck.doorOpened(parkedClosed))
        assertNull(Cs11DepartureCheck.reminder(parkedClosed))

        val drivingOpen = departure(gear = 3, driverDoor = 1)
        assertFalse(Cs11DepartureCheck.doorOpened(drivingOpen))
        assertNull(Cs11DepartureCheck.reminder(drivingOpen))

        val parkedOpen = departure(
            gear = 0,
            driverDoor = 1,
            driverWindow = 8,
            sunroof = 3,
            hood = 1,
            trunk = 1,
            fuelFlap = 1,
            tire = 102.0,
            highBeam = 1,
        )
        assertTrue(Cs11DepartureCheck.doorOpened(parkedOpen))
        val reminder = Cs11DepartureCheck.reminder(parkedOpen)!!
        assertTrue(reminder.contains("主驾车窗未关"))
        assertTrue(reminder.contains("天窗未关"))
        assertTrue(reminder.contains("引擎盖未关"))
        assertTrue(reminder.contains("后备箱未关"))
        assertTrue(reminder.contains("油箱盖未关"))
        assertTrue(reminder.contains("左前胎压偏低"))
        assertTrue(reminder.contains("远光灯未关"))
    }

    @Test
    fun climateMappingUsesCatalogLoopBlowAndSeatValues() {
        assertEquals("外循环", Cs11ClimateMap.loopLabel(2))
        assertEquals("内循环", Cs11ClimateMap.loopLabel(4))
        assertEquals(4, Cs11ClimateMap.nextLoopMode(2))
        assertEquals(2, Cs11ClimateMap.nextLoopMode(4))
        assertEquals("吹面", Cs11ClimateMap.blowingLabel(1))
        assertEquals(2, Cs11ClimateMap.nextBlowingMode(1))
        assertEquals(3, Cs11ClimateMap.nextBlowingMode(2))
        assertEquals(1, Cs11ClimateMap.nextBlowingMode(6))
        assertEquals(20.0, Cs11ClimateMap.nudgeTemperature(19.5, 0.5), 0.0)
        assertEquals(16.0, Cs11ClimateMap.nudgeTemperature(16.0, -0.5), 0.0)
        assertEquals(31.0, Cs11ClimateMap.nudgeTemperature(31.0, 0.5), 0.0)
        assertEquals(1, Cs11ClimateMap.DRIVER_SEAT)
        assertEquals(1, Cs11ClimateMap.seatVentLevel(true))
        assertEquals(0, Cs11ClimateMap.seatVentLevel(false))
    }

    private fun departure(
        gear: Int,
        driverDoor: Int,
        driverWindow: Int = 1,
        sunroof: Int = 1,
        hood: Int = 2,
        trunk: Int = 2,
        fuelFlap: Int = 2,
        tire: Double = 230.0,
        highBeam: Int = 0,
    ) = Cs11DepartureState(
        gear = gear,
        doors = listOf("主驾车门" to driverDoor, "副驾车门" to 2, "左后车门" to 2, "右后车门" to 2),
        windows = listOf("主驾车窗" to driverWindow, "副驾车窗" to 1, "左后车窗" to 1, "右后车窗" to 1),
        sunroof = sunroof,
        hood = hood,
        trunk = trunk,
        fuelFlap = fuelFlap,
        tiresKpa = listOf("左前胎压" to tire, "右前胎压" to 230.0, "左后胎压" to 230.0, "右后胎压" to 230.0),
        tireMonitor = listOf("左前胎压" to 0, "右前胎压" to 0, "左后胎压" to 0, "右后胎压" to 0),
        lights = listOf("远光灯" to highBeam, "位置灯" to 0, "前雾灯" to 0, "后雾灯" to 0),
        fuelLowFlag = false,
    )
}
