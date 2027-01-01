package com.shilapi.xcertplay

import com.shilapi.xcertplay.cs11.Cs11VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Cs11VehicleSnapshotTest {
    @Test
    fun probeMileageAndRangeConvertToKilometres() {
        assertEquals("93028.1 km", Cs11VehicleSnapshot.metersToKm(93028129))
        assertEquals("220 km", Cs11VehicleSnapshot.km(220))
        assertEquals("1443.4 km", Cs11VehicleSnapshot.tenthsKm(14434))
        assertEquals("7617 km", Cs11VehicleSnapshot.km(7617))
    }

    @Test
    fun unavailableVendorSentinelsStayBlank() {
        assertTrue(Cs11VehicleSnapshot.unavailableNumber(-2147483647))
        assertEquals("—", Cs11VehicleSnapshot.temperatureC(-500.0))
        assertEquals("—", Cs11VehicleSnapshot.fanLevel(-2147483647, 7))
        assertEquals("5 / 7", Cs11VehicleSnapshot.fanLevel(5, 7))
    }

    @Test
    fun gearDoorAndAmbientMatchTheProbeSnapshot() {
        assertEquals("P", Cs11VehicleSnapshot.gear(0))
        assertEquals("关", Cs11VehicleSnapshot.door(2))
        assertEquals("已锁", Cs11VehicleSnapshot.lock(1))
        assertEquals("12.5 °C", Cs11VehicleSnapshot.ambientFromSignal(1250))
        assertEquals("21.0 / 50 L", Cs11VehicleSnapshot.fuelLitres(21.0, 50.0))
        assertEquals("102 kPa", Cs11VehicleSnapshot.tirePressure(102.0))
        assertEquals("—", Cs11VehicleSnapshot.tirePressure(0.0))
    }
}
