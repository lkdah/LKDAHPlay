package com.shilapi.xcertplay.cs11

/**
 * Overlay text and warning flags for the CarPlay driving strip.
 *
 * Probe encodings used here: gear 0/1/2/3 = P/R/N/D, door 1 = open, fuel-low flags non-zero,
 * tyre monitor data non-zero. Absolute tyre pressure is shown as kPa; 180 kPa is the low
 * threshold until the car confirms the unit. The 2026-12-31 parked probe read 102.0 on all
 * four tyres, so that threshold still needs on-car confirmation.
 */
internal data class Cs11DriveStatus(
    val available: Boolean,
    val speedKmh: Double?,
    val gear: Int?,
    val fuelLitres: Double?,
    val fuelFullLitres: Double?,
    val fuelLowFlag: Boolean,
    val tiresKpa: List<Double?>,
    val tireMonitor: List<Int?>,
    val doorsOpen: List<String>,
)

internal data class Cs11DriveOverlayModel(
    val speedLine: String,
    val fuelLine: String,
    val tireLine: String,
    val warningLine: String?,
    val fuelLow: Boolean,
    val tireLow: Boolean,
    val doorOpen: Boolean,
)

internal object Cs11DriveWarnings {
    const val LOW_TIRE_KPA = 180.0
    const val LOW_FUEL_LITRES = 8.0

    fun overlay(status: Cs11DriveStatus): Cs11DriveOverlayModel {
        val fuelLow = fuelLow(status)
        val tireLow = status.tiresKpa.indices.any { index ->
            tireLow(status.tiresKpa.getOrNull(index), status.tireMonitor.getOrNull(index))
        }
        val doorOpen = status.doorsOpen.isNotEmpty()
        val warnings = mutableListOf<String>()
        if (doorOpen) warnings += status.doorsOpen.joinToString("、") + "开"
        if (tireLow) warnings += "胎压偏低"
        if (fuelLow) warnings += "油量偏低"
        return Cs11DriveOverlayModel(
            speedLine = Cs11VehicleSnapshot.speedKmh(status.speedKmh) + "  " + Cs11VehicleSnapshot.gear(status.gear),
            fuelLine = "油 " + Cs11VehicleSnapshot.fuelLitres(status.fuelLitres, status.fuelFullLitres),
            tireLine = "胎 " + status.tiresKpa.joinToString(" ") { compactTire(it) },
            warningLine = warnings.takeIf { it.isNotEmpty() }?.joinToString(" · "),
            fuelLow = fuelLow,
            tireLow = tireLow,
            doorOpen = doorOpen,
        )
    }

    fun fuelLow(status: Cs11DriveStatus): Boolean {
        if (status.fuelLowFlag) return true
        val litres = status.fuelLitres ?: return false
        if (Cs11VehicleSnapshot.unavailableNumber(litres) || litres < 0) return false
        val full = status.fuelFullLitres
        if (full != null && !Cs11VehicleSnapshot.unavailableNumber(full) && full > 0) {
            return litres / full <= 0.15 || litres <= LOW_FUEL_LITRES
        }
        return litres <= LOW_FUEL_LITRES
    }

    fun tireLow(pressure: Double?, monitor: Int?): Boolean {
        if (monitor != null && !Cs11VehicleSnapshot.unavailableNumber(monitor) && monitor != 0) return true
        if (pressure == null || Cs11VehicleSnapshot.unavailableNumber(pressure) || pressure <= 0.0) return false
        return pressure < LOW_TIRE_KPA
    }

    fun doorOpen(code: Int?): Boolean = code == 1

    private fun compactTire(value: Double?): String {
        if (value == null || Cs11VehicleSnapshot.unavailableNumber(value) || value <= 0.0) return "—"
        return (value + 0.5).toInt().toString()
    }
}
