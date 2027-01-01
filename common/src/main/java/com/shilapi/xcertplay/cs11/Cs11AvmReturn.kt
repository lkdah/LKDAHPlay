package com.shilapi.xcertplay.cs11

/**
 * 360 wake / return latch. Sensor reasons stay latched until every enabled reason is gone,
 * then the previous CarPlay or LKDAHPlay screen should come back.
 *
 * Manual opens do not latch, so leaving 360 after a toolbox tap is left to the driver.
 */
internal data class Cs11AvmDecision(
    val wakeReason: String?,
    val latched: Boolean,
    val shouldWake: Boolean,
    val shouldReturn: Boolean,
)

internal object Cs11AvmReturn {
    fun wakeReason(
        gear: Int,
        indicator: Int,
        radarCm: Int,
        reverseEnabled: Boolean,
        turnEnabled: Boolean,
        radarEnabled: Boolean,
    ): String? = when {
        reverseEnabled && gear == 1 -> "R 档"
        turnEnabled && indicator != 0 -> "转向灯"
        radarEnabled && radarCm in 1..40 -> "雷达 ${radarCm}cm"
        else -> null
    }

    fun decide(
        latched: Boolean,
        lastWakeReason: String?,
        currentReason: String?,
    ): Cs11AvmDecision {
        if (currentReason != null) {
            val shouldWake = currentReason != lastWakeReason
            return Cs11AvmDecision(
                wakeReason = currentReason,
                latched = true,
                shouldWake = shouldWake,
                shouldReturn = false,
            )
        }
        return Cs11AvmDecision(
            wakeReason = null,
            latched = false,
            shouldWake = false,
            shouldReturn = latched,
        )
    }
}
