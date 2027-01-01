package com.shilapi.xcertplay.cs11

/**
 * One read-only CS11 vehicle snapshot, already converted into the strings the status page shows.
 *
 * The raw AdaptAPI / carsignal numbers come from the 2026-12-31 on-car probe. Units that the probe
 * could cross-check are converted here; values the car returned as unavailable stay as "—".
 */
internal data class Cs11VehicleSnapshot(
    val available: Boolean,
    val source: String,
    val rows: List<Pair<String, String>>,
) {
    companion object {
        val UNAVAILABLE = Cs11VehicleSnapshot(
            available = false,
            source = "这台设备没有 CS11 的空调、车身或车辆信号接口。",
            rows = emptyList(),
        )

        fun unavailableNumber(value: Number?): Boolean {
            if (value == null) return true
            val d = value.toDouble()
            return d == Int.MIN_VALUE.toDouble() || d == Int.MAX_VALUE.toDouble() || d <= -400.0
        }

        fun onOff(value: Boolean?): String = when (value) {
            true -> "开"
            false -> "关"
            null -> "—"
        }

        fun temperatureC(value: Double?): String =
            if (value == null || unavailableNumber(value)) "—" else String.format("%.1f °C", value)

        fun fanLevel(level: Int?, max: Int?): String {
            if (level == null || unavailableNumber(level)) return "—"
            return if (max != null && max > 0) "$level / $max" else level.toString()
        }

        fun gear(code: Int?): String = when (code) {
            0 -> "P"
            1 -> "R"
            2 -> "N"
            3 -> "D"
            null -> "—"
            else -> "档位 $code"
        }

        fun door(code: Int?): String = when (code) {
            1 -> "开"
            2 -> "关"
            null -> "—"
            else -> "状态 $code"
        }

        fun lock(code: Int?): String = when (code) {
            1 -> "已锁"
            2 -> "未锁"
            null -> "—"
            else -> "状态 $code"
        }

        /** Dashboard mileage on this firmware is metres; 93028129 → 93028.1 km. */
        fun metersToKm(meters: Number?): String {
            if (meters == null || unavailableNumber(meters) || meters.toDouble() < 0) return "—"
            return String.format("%.1f km", meters.toDouble() / 1000.0)
        }

        /** carsignal trip distance matched the dashboard trip when divided by 10. */
        fun tenthsKm(value: Number?): String {
            if (value == null || unavailableNumber(value) || value.toDouble() < 0) return "—"
            return String.format("%.1f km", value.toDouble() / 10.0)
        }

        fun km(value: Number?): String {
            if (value == null || unavailableNumber(value) || value.toDouble() < 0) return "—"
            return String.format("%.0f km", value.toDouble())
        }

        fun fuelLitres(level: Double?, full: Double?): String {
            if (level == null || unavailableNumber(level)) return "—"
            return if (full != null && !unavailableNumber(full) && full > 0) {
                String.format("%.1f / %.0f L", level, full)
            } else {
                String.format("%.1f L", level)
            }
        }

        /**
         * Probe value 1250 with unit 0. Dividing by 100 gives 12.5 °C, which matches a late-December
         * cabin reading better than 125 °C. Confirm on the car before treating it as exact.
         */
        fun ambientFromSignal(raw: Int?): String {
            if (raw == null || unavailableNumber(raw)) return "—"
            return String.format("%.1f °C", raw / 100.0)
        }

        fun speedKmh(value: Number?): String {
            if (value == null || unavailableNumber(value) || value.toDouble() < 0) return "—"
            return String.format("%.0f km/h", value.toDouble())
        }

        /**
         * carsignal `GET_TirePAbsltVal*` returned 102.0 on all four tyres during the parked probe.
         * Show the raw reading as kPa until the car confirms the unit.
         */
        fun tirePressure(value: Double?): String {
            if (value == null || unavailableNumber(value) || value <= 0.0) return "—"
            return String.format("%.0f kPa", value)
        }
    }
}
