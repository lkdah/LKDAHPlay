package com.shilapi.xcertplay.cs11

import android.content.Context
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import java.lang.reflect.Proxy

/**
 * Read-only access to the CS11 AdaptAPI and carsignal interfaces found on firmware 19.01.12.
 *
 * This unit has no `com.ecarx.xui.adaptapi.car.Car`. The probe on 2026-12-31 read HVAC through
 * `Hvac.create`, cabin totals through `Vehicle.create`, and doors/gear/ambient through the
 * `carsignal` binder. None of the set/control methods are called here.
 */
internal class Cs11VehicleReader(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var hvac: Any? = null
    private var vehicle: Any? = null
    private var signals: Any? = null
    private var watching = false

    fun connect(): Boolean {
        hvac = createVendor("com.ecarx.xui.adaptapi.hvac.Hvac")
        vehicle = createVendor("com.ecarx.xui.adaptapi.vehicle.Vehicle")
        signals = bindCarSignal()
        val ok = hvac != null || vehicle != null || signals != null
        Log.i(TAG, "cs11 vehicle reader hvac=${hvac != null} vehicle=${vehicle != null} signals=${signals != null}")
        return ok
    }

    fun read(): Cs11VehicleSnapshot {
        if (hvac == null && vehicle == null && signals == null && !connect()) {
            return Cs11VehicleSnapshot.UNAVAILABLE
        }
        val state = invoke(hvac, "getHvacState")
        val dashboard = invoke(vehicle, "getDashboard")
        val mileage = invoke(dashboard, "getMileageInfo")
        val rows = mutableListOf<Pair<String, String>>()

        rows += "空调" to Cs11VehicleSnapshot.onOff(invoke(state, "isHvacOn") as? Boolean)
        rows += "压缩机" to Cs11VehicleSnapshot.onOff(invoke(state, "isAcOn") as? Boolean)
        rows += "自动空调" to Cs11VehicleSnapshot.onOff(invoke(state, "isAirConditionerAutoModeOn") as? Boolean)
        rows += "主驾温度" to Cs11VehicleSnapshot.temperatureC((invoke(state, "getLeftAreaTemperature") as? Number)?.toDouble())
        rows += "副驾温度" to Cs11VehicleSnapshot.temperatureC((invoke(state, "getRightAreaTemperature") as? Number)?.toDouble())
        rows += "风量" to Cs11VehicleSnapshot.fanLevel(
            (invoke(state, "getBlowingLevel") as? Number)?.toInt(),
            (invoke(hvac, "getMaxBlowingLevel") as? Number)?.toInt(),
        )
        rows += "前除霜最大" to Cs11VehicleSnapshot.onOff(invoke(state, "isFrontDefrostingMax") as? Boolean)
        rows += "后除霜" to Cs11VehicleSnapshot.onOff(invoke(state, "isRearDefrosting") as? Boolean)
        rows += "主驾座椅加热" to Cs11VehicleSnapshot.onOff(invoke(state, "isDriverSeatHeatingOn") as? Boolean)
        rows += "副驾座椅加热" to Cs11VehicleSnapshot.onOff(invoke(state, "isPassegerSeatHeatingOn") as? Boolean)
        rows += "分区空调" to Cs11VehicleSnapshot.onOff(invoke(state, "isDualOn") as? Boolean)
        rows += "内循环模式" to Cs11ClimateMap.loopLabel((invoke(state, "getLoopMode") as? Number)?.toInt())
        rows += "出风模式" to Cs11ClimateMap.blowingLabel((invoke(state, "getBlowingMode") as? Number)?.toInt())
        rows += "AC MAX" to Cs11VehicleSnapshot.onOff(invoke(state, "isAcMax") as? Boolean)
        rows += "主驾座椅通风" to seatVentLabel(state)

        rows += "车速" to Cs11VehicleSnapshot.speedKmh(invoke(dashboard, "getVehicleSpeed") as? Number)
        rows += "档位" to Cs11VehicleSnapshot.gear(signalInt("GET_GearLvrIndcn"))
        rows += "油量" to Cs11VehicleSnapshot.fuelLitres(
            (invoke(dashboard, "getFuelLevel") as? Number)?.toDouble(),
            (invoke(dashboard, "getFullFuelLevel") as? Number)?.toDouble(),
        )
        rows += "续航" to (
            Cs11VehicleSnapshot.km(signalInt("GET_DstToEmptyIndcd_DstToEmpty")).takeIf { it != "—" }
                ?: Cs11VehicleSnapshot.metersToKm(invoke(mileage, "getEnduranceMileage") as? Number)
            )
        rows += "总里程" to Cs11VehicleSnapshot.metersToKm(invoke(mileage, "getTotalMileage") as? Number)
        rows += "小计里程" to (
            Cs11VehicleSnapshot.tenthsKm(signalInt("GET_DstTrvld1")).takeIf { it != "—" }
                ?: Cs11VehicleSnapshot.metersToKm(invoke(mileage, "getTripMileage") as? Number)
            )
        rows += "距下次保养" to (
            Cs11VehicleSnapshot.km(signalInt("GET_DstToSrv")).takeIf { it != "—" }
                ?: Cs11VehicleSnapshot.metersToKm(invoke(mileage, "getNextMaintenanceMileage") as? Number)
            )
        rows += "车外温度" to Cs11VehicleSnapshot.ambientFromSignal(signalInt("GET_AmbTIndcdWithUnit_AmbTIndcd"))

        rows += "主驾车门" to Cs11VehicleSnapshot.door(signalInt("GET_DoorDrvrSts"))
        rows += "副驾车门" to Cs11VehicleSnapshot.door(signalInt("GET_DoorPassSts"))
        rows += "左后车门" to Cs11VehicleSnapshot.door(signalInt("GET_DoorDrvrReSts"))
        rows += "右后车门" to Cs11VehicleSnapshot.door(signalInt("GET_DoorPassReSts"))
        rows += "主驾车锁" to Cs11VehicleSnapshot.lock(signalInt("GET_DoorDrvrLockSts"))
        rows += "中控锁" to Cs11VehicleSnapshot.lock(signalInt("GET_LockgCenSts_LockSt"))
        rows += "主驾车窗位置" to numberOrDash(signalInt("GET_WinPosnStsAtDrvr"))
        rows += "副驾车窗位置" to numberOrDash(signalInt("GET_WinPosnStsAtPass"))
        rows += "左后车窗位置" to numberOrDash(signalInt("GET_WinPosnStsAtDrvrRe"))
        rows += "右后车窗位置" to numberOrDash(signalInt("GET_WinPosnStsAtPassRe"))
        rows += "天窗" to numberOrDash(signalInt("GET_SunRoofPosnSts"))
        rows += "引擎盖" to Cs11VehicleSnapshot.door(signalInt("GET_HoodSts"))
        rows += "后备箱" to Cs11VehicleSnapshot.door(signalInt("GET_TrSts"))
        rows += "油箱盖" to Cs11VehicleSnapshot.door(signalInt("GET_TankFlapSts"))
        rows += "远光灯" to onOffSignal(signalInt("GET_BeamHiIndcn"))
        rows += "位置灯" to onOffSignal(signalInt("GET_LiPosnIndcnDisp"))
        rows += "前雾灯" to onOffSignal(signalInt("GET_FogIndcnFrnt"))
        rows += "后雾灯" to onOffSignal(signalInt("GET_FogIndcnReDisp"))
        rows += "左前胎压" to Cs11VehicleSnapshot.tirePressure(signalDouble("GET_TirePAbsltValFrntle_TirepabsltVal1"))
        rows += "右前胎压" to Cs11VehicleSnapshot.tirePressure(signalDouble("GET_TirePAbsltValFrntRi_TirePAbsltVal1"))
        rows += "左后胎压" to Cs11VehicleSnapshot.tirePressure(signalDouble("GET_TirePAbsltValReLe_TirePAbsltVal1"))
        rows += "右后胎压" to Cs11VehicleSnapshot.tirePressure(signalDouble("GET_TirePAbsltValReRi_TirePAbsltVal1"))

        val sources = listOfNotNull(
            hvac?.let { "空调" },
            vehicle?.let { "车身" },
            signals?.let { "车辆信号" },
        )
        return Cs11VehicleSnapshot(
            available = true,
            source = "来自 " + sources.joinToString("、") + "。胎压走车辆信号。车窗和门锁只显示，不写入。",
            rows = rows,
        )
    }

    fun startWatch(onChange: () -> Unit) {
        if (watching) return
        val target = hvac ?: createVendor("com.ecarx.xui.adaptapi.hvac.Hvac").also { hvac = it } ?: return
        val callbackType = runCatching { Class.forName("com.ecarx.xui.adaptapi.hvac.IHvacCallback") }.getOrNull() ?: return
        val proxy = Proxy.newProxyInstance(callbackType.classLoader, arrayOf(callbackType)) { _, method, _ ->
            if (method.name == "onStateChanged" || method.name == "onHvacAvailable") {
                main.post(onChange)
            }
            null
        }
        runCatching { target.javaClass.getMethod("setCallback", callbackType).invoke(target, proxy) }
            .onFailure { Log.w(TAG, "hvac callback not registered", it) }
            .onSuccess { watching = true }
    }

    fun stopWatch() {
        val target = hvac ?: return
        val callbackType = runCatching { Class.forName("com.ecarx.xui.adaptapi.hvac.IHvacCallback") }.getOrNull() ?: return
        runCatching { target.javaClass.getMethod("setCallback", callbackType).invoke(target, null) }
        watching = false
    }

    private fun createVendor(className: String): Any? = runCatching {
        Class.forName(className).getMethod("create", Context::class.java).invoke(null, app)
    }.getOrNull()

    private fun bindCarSignal(): Any? = runCatching {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "carsignal") as? IBinder ?: return null
        Class.forName("ecarx.arccore.carsignalcommon.ICarSignalManager\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder)
    }.getOrNull()

    private fun invoke(target: Any?, name: String): Any? {
        if (target == null) return null
        return runCatching { target.javaClass.getMethod(name).invoke(target) }.getOrNull()
    }

    private fun signalInt(name: String): Int? {
        val value = invoke(signals, name) ?: return null
        return (value as? Number)?.toInt()
    }

    private fun signalDouble(name: String): Double? {
        val value = invoke(signals, name) ?: return null
        return (value as? Number)?.toDouble()
    }

    fun hvacHandle(): Any? {
        if (hvac == null) connect()
        return hvac
    }

    private fun numberOrDash(value: Any?): String {
        val number = value as? Number ?: return "—"
        return if (Cs11VehicleSnapshot.unavailableNumber(number)) "—" else number.toString()
    }

    private fun onOffSignal(value: Int?): String = when {
        value == null || Cs11VehicleSnapshot.unavailableNumber(value) -> "—"
        value == 0 -> "关"
        else -> "开"
    }

    private fun seatVentLabel(state: Any?): String {
        val level = (invoke(state, "getSeatVentilationLevel", Cs11ClimateMap.DRIVER_SEAT) as? Number)?.toInt()
        return when {
            level == null || Cs11VehicleSnapshot.unavailableNumber(level) -> "—"
            level == 0 -> "关"
            else -> "开 $level"
        }
    }

    private fun invoke(target: Any?, name: String, arg: Int): Any? {
        if (target == null) return null
        return runCatching {
            target.javaClass.getMethod(name, Int::class.javaPrimitiveType).invoke(target, arg)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "LKDAHPlay-Vehicle"
    }
}
