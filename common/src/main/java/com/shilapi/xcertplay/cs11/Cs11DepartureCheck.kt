package com.shilapi.xcertplay.cs11

/**
 * Read-only departure reminder: P gear plus a door opening.
 *
 * Closed encodings from the 2026-12-31 probe: doors/hood/trunk/fuel flap = 2, windows rear = 1,
 * sunroof = 1. Driver window was 8 while parked, so any window value other than 0/1 is treated
 * as open until the car confirms the scale. Lights use the indicator signals that existed on
 * that probe. Missing signals are skipped.
 */
internal data class Cs11DepartureState(
    val gear: Int?,
    val doors: List<Pair<String, Int?>>,
    val windows: List<Pair<String, Int?>>,
    val sunroof: Int?,
    val hood: Int?,
    val trunk: Int?,
    val fuelFlap: Int?,
    val tiresKpa: List<Pair<String, Double?>>,
    val tireMonitor: List<Pair<String, Int?>>,
    val lights: List<Pair<String, Int?>>,
    val fuelLowFlag: Boolean,
)

internal object Cs11DepartureCheck {
    fun doorOpened(state: Cs11DepartureState): Boolean =
        state.gear == 0 && state.doors.any { Cs11DriveWarnings.doorOpen(it.second) }

    fun issues(state: Cs11DepartureState): List<String> {
        val found = mutableListOf<String>()
        state.windows.forEach { (name, value) ->
            if (windowOpen(value)) found += "${name}未关"
        }
        if (coverOpen(state.sunroof, closed = setOf(0, 1))) found += "天窗未关"
        if (coverOpen(state.hood, closed = setOf(0, 2))) found += "引擎盖未关"
        if (coverOpen(state.trunk, closed = setOf(0, 2))) found += "后备箱未关"
        if (coverOpen(state.fuelFlap, closed = setOf(0, 2))) found += "油箱盖未关"
        state.tiresKpa.forEachIndexed { index, (name, pressure) ->
            val monitor = state.tireMonitor.getOrNull(index)?.second
            if (Cs11DriveWarnings.tireLow(pressure, monitor)) found += "${name}偏低"
        }
        state.lights.forEach { (name, value) ->
            if (value != null && !Cs11VehicleSnapshot.unavailableNumber(value) && value != 0) {
                found += "${name}未关"
            }
        }
        if (state.fuelLowFlag) found += "油量偏低"
        return found
    }

    fun reminder(state: Cs11DepartureState): String? {
        if (!doorOpened(state)) return null
        val issues = issues(state)
        return if (issues.isEmpty()) {
            "已驻车开门。车窗、天窗、舱盖、胎压和灯光看起来没有遗留。"
        } else {
            "离车检查：" + issues.joinToString("、")
        }
    }

    fun windowOpen(value: Int?): Boolean {
        if (value == null || Cs11VehicleSnapshot.unavailableNumber(value)) return false
        return value != 0 && value != 1
    }

    private fun coverOpen(value: Int?, closed: Set<Int>): Boolean {
        if (value == null || Cs11VehicleSnapshot.unavailableNumber(value)) return false
        return value !in closed
    }
}
