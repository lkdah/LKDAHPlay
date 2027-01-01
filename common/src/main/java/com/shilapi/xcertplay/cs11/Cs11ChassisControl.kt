package com.shilapi.xcertplay.cs11

import android.util.Log

/**
 * Drive mode, ESC sport and steering assist writes through carsignal.
 *
 * These change vehicle behaviour. They only go out while the lever is in P and speed is 0.
 */
internal object Cs11ChassisControl {
    fun parked(): Boolean {
        val gear = Cs11CarBus.getInt("GET_GearLvrIndcn") ?: return false
        val speed = Cs11CarBus.getInt("GET_VehSpdIndcd_VehSpdIndcd") ?: 0
        return gear == 0 && speed == 0
    }

    fun setDriveMode(mode: Int): Boolean = write("SET_DrvModReq", mode)

    fun setEscSport(on: Boolean): Boolean =
        write("SET_EscSptModReqdByDrvr_EscSptModReqdByDrvr", if (on) 1 else 0)

    fun setSteerLevel(level: Int): Boolean = write("SET_SteerSetg_SteerAsscLvl", level)

    fun statusLine(): String {
        val mode = Cs11CarBus.getInt("GET_DrvrDesDir") ?: -1
        val parked = if (parked()) "P 档且静止" else "未停稳，底盘写入已锁住"
        return "驾驶相关状态 $mode，$parked"
    }

    private fun write(name: String, value: Int): Boolean {
        if (!parked()) {
            Log.w(TAG, "$name blocked: car not parked")
            return false
        }
        return Cs11CarBus.setChar(name, value)
    }

    private const val TAG = "LKDAHPlay-Chassis"
}
