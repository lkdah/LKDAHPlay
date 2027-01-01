package com.shilapi.xcertplay.cs11

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.shilapi.xcertplay.CarPlayHostActivity
import com.shilapi.xcertplay.DiPlayActivity
import com.shilapi.xcertplay.DiPlayScreenState

/**
 * 360 wake rules copied from the HY toolbox feature list: turn signal, close radar, R gear.
 *
 * The car exposes `avm_service` / `com.ecarx.IAvmService`, but the probe catalog did not include
 * that interface. This class binds the service, logs its methods, and tries the common start/show
 * names. If none work it opens the factory 360 test activity when that package is present.
 *
 * When a sensor wake ends, [tick] hides 360 if a stop method exists and brings back the previous
 * CarPlay or LKDAHPlay screen. Manual opens stay until the driver leaves them.
 */
internal object Cs11AvmWake {
    @Volatile var turnEnabled = true
    @Volatile var radarEnabled = true
    @Volatile var reverseEnabled = true
    @Volatile var lastReason = "尚未触发"
    @Volatile private var latched = false
    @Volatile private var lastWakeReason: String? = null
    @Volatile private var returnToCarPlay = false

    fun tick(context: Context): String? =
        tick(context, currentGear(), currentIndicator(), currentRadar())

    fun tick(context: Context, gear: Int, indicator: Int, radarCm: Int): String? {
        val reason = Cs11AvmReturn.wakeReason(
            gear = gear,
            indicator = indicator,
            radarCm = radarCm,
            reverseEnabled = reverseEnabled,
            turnEnabled = turnEnabled,
            radarEnabled = radarEnabled,
        )
        val decision = Cs11AvmReturn.decide(latched, lastWakeReason, reason)
        latched = decision.latched
        if (decision.shouldWake && decision.wakeReason != null) {
            lastWakeReason = decision.wakeReason
            lastReason = decision.wakeReason
            rememberReturnTarget(context)
            open(context, decision.wakeReason)
            return decision.wakeReason
        }
        if (decision.shouldReturn) {
            lastWakeReason = null
            lastReason = "已返回"
            closeAndReturn(context)
            return lastReason
        }
        return null
    }

    fun open(context: Context, reason: String): Boolean {
        lastReason = reason
        if (invokeAvm(start = true)) return true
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
        latched = false
        lastWakeReason = null
    }

    private fun rememberReturnTarget(context: Context) {
        returnToCarPlay = DiPlayScreenState.carPlayHostVisible || context is CarPlayHostActivity
    }

    private fun closeAndReturn(context: Context) {
        invokeAvm(start = false)
        val target = if (returnToCarPlay) CarPlayHostActivity::class.java else DiPlayActivity::class.java
        val launch = Intent(context, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context is Activity) {
            runCatching { context.startActivity(launch) }
        } else {
            runCatching { context.applicationContext.startActivity(launch) }
        }
        Log.i(TAG, "360 return to ${target.simpleName}")
    }

    private fun currentGear(): Int =
        if (Cs11CarBus.available()) Cs11CarBus.getInt("GET_GearLvrIndcn") ?: 0 else 0

    private fun currentIndicator(): Int =
        if (Cs11CarBus.available()) Cs11CarBus.getInt("GET_IndcrSts") ?: 0 else 0

    private fun currentRadar(): Int {
        if (!Cs11CarBus.available()) return 0
        return RADAR_SIGNALS.mapNotNull { Cs11CarBus.getInt(it) }.filter { it > 0 }.minOrNull() ?: 0
    }

    private fun invokeAvm(start: Boolean): Boolean = runCatching {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "avm_service") as? IBinder ?: return false
        val stub = Class.forName("com.ecarx.IAvmService\$Stub")
        val service = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder) ?: return false
        val names = service.javaClass.methods.map { it.name }.distinct().sorted()
        Log.i(TAG, "avm methods=$names")
        val method = service.javaClass.methods.firstOrNull {
            it.parameterTypes.isEmpty() && it.name.lowercase().let { n ->
                if (start) {
                    n.contains("start") || n.contains("show") || n.contains("open") || n.contains("enter")
                } else {
                    n.contains("stop") || n.contains("hide") || n.contains("close") ||
                        n.contains("exit") || n.contains("leave")
                }
            }
        } ?: return false
        method.invoke(service)
        true
    }.getOrDefault(false)

    private val RADAR_SIGNALS = listOf(
        "GET_SnsrParkAssiFrnt_DstOfSnsrInsdLe",
        "GET_SnsrParkAssiFrnt_DstOfSnsrInsdRi",
        "GET_SnsrParkAssiRe_DstOfSnsrInsdLe",
        "GET_SnsrParkAssiRe_DstOfSnsrInsdRi",
    )

    private const val TAG = "LKDAHPlay-Avm"
}
