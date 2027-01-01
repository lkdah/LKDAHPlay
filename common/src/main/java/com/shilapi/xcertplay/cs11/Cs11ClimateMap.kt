package com.shilapi.xcertplay.cs11

/**
 * HVAC labels and next-step mapping from the CS11 AdaptAPI catalog.
 *
 * Loop: 2 external, 4 internal. Blowing: 1 face, 2 leg, 3 face+leg, 4 defrost, 6 leg+defrost.
 * Dual-zone temperatures step by 0.5 °C between 16 and 31. Driver seat ventilation uses zone 1.
 */
internal object Cs11ClimateMap {
    const val LOOP_EXTERNAL = 2
    const val LOOP_INTERNAL = 4
    const val BLOW_FACE = 1
    const val BLOW_LEG = 2
    const val BLOW_FACE_LEG = 3
    const val BLOW_DEFROST = 4
    const val BLOW_LEG_DEFROST = 6
    const val DRIVER_SEAT = 1
    const val TEMP_MIN = 16.0
    const val TEMP_MAX = 31.0
    const val TEMP_STEP = 0.5

    private val blowingCycle = listOf(BLOW_FACE, BLOW_LEG, BLOW_FACE_LEG, BLOW_DEFROST, BLOW_LEG_DEFROST)

    fun loopLabel(mode: Int?): String = when (mode) {
        LOOP_INTERNAL -> "内循环"
        LOOP_EXTERNAL -> "外循环"
        1 -> "循环默认"
        null -> "—"
        else -> if (Cs11VehicleSnapshot.unavailableNumber(mode)) "—" else "循环 $mode"
    }

    fun blowingLabel(mode: Int?): String = when (mode) {
        BLOW_FACE -> "吹面"
        BLOW_LEG -> "吹脚"
        BLOW_FACE_LEG -> "吹面脚"
        BLOW_DEFROST -> "吹窗"
        BLOW_LEG_DEFROST -> "吹脚窗"
        5 -> "吹面窗"
        7 -> "吹全部"
        null -> "—"
        else -> if (Cs11VehicleSnapshot.unavailableNumber(mode)) "—" else "出风 $mode"
    }

    fun nextLoopMode(current: Int?): Int =
        if (current == LOOP_INTERNAL) LOOP_EXTERNAL else LOOP_INTERNAL

    fun nextBlowingMode(current: Int?): Int {
        val index = blowingCycle.indexOf(current)
        return if (index < 0) BLOW_FACE else blowingCycle[(index + 1) % blowingCycle.size]
    }

    fun clampTemperature(value: Double): Double = value.coerceIn(TEMP_MIN, TEMP_MAX)

    fun nudgeTemperature(current: Double, delta: Double): Double =
        clampTemperature(current + delta)

    fun seatVentLevel(on: Boolean): Int = if (on) 1 else 0
}
