package com.shilapi.xcertplay.cs11

import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log

/**
 * 360 wake rules copied from the HY toolbox feature list: turn signal, close radar, R gear.
 *
 * The car exposes `avm_service` / `com.ecarx.IAvmService`, but the probe catalog did not include
 * that interface. This class binds the service, logs its methods, and tries the common start/show
 * names. If none work it opens the factory 360 test activity when that package is present.
 */
internal object Cs11AvmWake {
    @Volatile var turnEnabled = true
    @Volatile var radarEnabled = true
    @Volatile var reverseEnabled = true
    @Volatile var lastReason = "尚未触发"

    fun tick(context: Context): String? {
        val gear = currentGear()
        val indicator = currentIndicator()
        val radar = currentRadar()
        val reason = when {
            reverseEnabled && gear == 1 -> "R 档"
            turnEnabled && indicator != 0 -> "转向灯"
            radarEnabled && radar in 1..40 -> "雷达 ${radar}cm"
            else -> null
        } ?: return null
        if (reason == lastReason) return null
        lastReason = reason
        open(context, reason)
        return reason
    }

    fun open(context: Context, reason: String): Boolean {
        lastReason = reason
        if (invokeAvm()) return true
        val launch = context.packageManager.getLaunchIntentForPackage("ecarx.pac")
            ?: Intent().setClassName("ecarx.factorymode", "ecarx.factorymode.camera360.Act360Test")
        return runCatching {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun resetLatch() {
        lastReason = "尚未触发"
    }

    private fun currentGear(): Int =
        if (Cs11CarBus.available()) Cs11CarBus.getInt("GET_GearLvrIndcn") ?: 0 else 0

    private fun currentIndicator(): Int =
        if (Cs11CarBus.available()) Cs11CarBus.getInt("GET_IndcrSts") ?: 0 else 0

    private fun currentRadar(): Int {
        if (!Cs11CarBus.available()) return 0
        return listOf(
            "GET_SnsrParkAssiFrnt_DstOfSnsrInsdLe",
            "GET_SnsrParkAssiFrnt_DstOfSnsrInsdRi",
            "GET_SnsrParkAssiRe_DstOfSnsrInsdLe",
            "GET_SnsrParkAssiRe_DstOfSnsrInsdRi",
        ).mapNotNull { Cs11CarBus.getInt(it) }.filter { it > 0 }.minOrNull() ?: 0
    }

    private fun invokeAvm(): Boolean = runCatching {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "avm_service") as? IBinder ?: return false
        val stub = Class.forName("com.ecarx.IAvmService\$Stub")
        val service = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder) ?: return false
        val names = service.javaClass.methods.map { it.name }.distinct().sorted()
        Log.i(TAG, "avm methods=$names")
        val start = service.javaClass.methods.firstOrNull {
            it.parameterTypes.isEmpty() && it.name.lowercase().let { n ->
                n.contains("start") || n.contains("show") || n.contains("open") || n.contains("enter")
            }
        } ?: return false
        start.invoke(service)
        true
    }.getOrDefault(false)

    private const val TAG = "LKDAHPlay-Avm"
}
