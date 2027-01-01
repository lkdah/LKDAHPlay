package com.shilapi.xcertplay.cs11

import android.util.Log

/**
 * HVAC writes through the same `Hvac` object the 2026-12-31 probe used for reads.
 *
 * The factory climate app changed these values on the car; a third-party write has not been
 * confirmed yet. Window, door and lock writes are intentionally absent.
 */
internal class Cs11VehicleControl(private val reader: Cs11VehicleReader) {
    fun setPower(on: Boolean): Boolean = callBool("setHavcPower", on)
    fun setAc(on: Boolean): Boolean = callBool("setAc", on)
    fun setFrontDefrostMax(on: Boolean): Boolean = callBool("setFrontDefrostingMax", on)
    fun setRearDefrost(on: Boolean): Boolean = callBool("setRearDefrosting", on)

    fun nudgeTemperature(delta: Double): Boolean {
        val state = invoke(reader.hvacHandle(), "getHvacState") ?: return false
        val left = (invoke(state, "getLeftAreaTemperature") as? Number)?.toDouble() ?: return false
        val right = (invoke(state, "getRightAreaTemperature") as? Number)?.toDouble() ?: left
        if (Cs11VehicleSnapshot.unavailableNumber(left)) return false
        val nextLeft = (left + delta).coerceIn(16.0, 31.0)
        val nextRight = (right + delta).coerceIn(16.0, 31.0)
        return call("setDoubleAreaTemperature", nextLeft, nextRight) ||
            (call("setLeftAreaTemperature", nextLeft) && call("setRightAreaTemperature", nextRight))
    }

    fun nudgeFan(delta: Int): Boolean {
        val hvac = reader.hvacHandle() ?: return false
        val state = invoke(hvac, "getHvacState") ?: return false
        val current = (invoke(state, "getBlowingLevel") as? Number)?.toInt() ?: return false
        val max = (invoke(hvac, "getMaxBlowingLevel") as? Number)?.toInt() ?: 7
        if (Cs11VehicleSnapshot.unavailableNumber(current)) return false
        return callInt("setBlowingLevel", (current + delta).coerceIn(0, max))
    }

    fun setDriverSeatHeat(on: Boolean): Boolean = callInt("setDriverSeatHeating", if (on) 1 else 0)
    fun setPassengerSeatHeat(on: Boolean): Boolean = callInt("setPassegerSeatHeating", if (on) 1 else 0)

    private fun callBool(name: String, value: Boolean): Boolean = call(name, value)
    private fun callInt(name: String, value: Int): Boolean = call(name, value)

    private fun call(name: String, vararg args: Any): Boolean {
        val hvac = reader.hvacHandle() ?: return false
        val types = args.map {
            when (it) {
                is Boolean -> Boolean::class.javaPrimitiveType
                is Int -> Int::class.javaPrimitiveType
                is Double -> Double::class.javaPrimitiveType
                else -> it.javaClass
            }
        }.toTypedArray()
        return runCatching {
            val result = hvac.javaClass.getMethod(name, *types).invoke(hvac, *args)
            Log.i(TAG, "hvac $name$args -> $result")
            result as? Boolean ?: true
        }.getOrElse {
            Log.w(TAG, "hvac $name failed", it)
            false
        }
    }

    private fun invoke(target: Any?, name: String): Any? {
        if (target == null) return null
        return runCatching { target.javaClass.getMethod(name).invoke(target) }.getOrNull()
    }

    private companion object {
        const val TAG = "LKDAHPlay-Control"
    }
}
