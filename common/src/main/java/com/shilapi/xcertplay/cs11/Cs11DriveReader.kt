package com.shilapi.xcertplay.cs11

import android.content.Context
import java.lang.reflect.Method

/**
 * Lightweight CS11 reads for the driving overlay, 360 return, and departure check.
 *
 * Signal names come from the 2026-12-31 catalog. Fuel litres still come from the dashboard
 * object because `GET_FuLvlIndcd_FuLvlValFromFuTbl` is not litres.
 */
internal class Cs11DriveReader(context: Context) {
    private val app = context.applicationContext
    private var vehicle: Any? = null
    private val methods = HashMap<String, Method>()
    private var lastDoorCodes: List<Pair<String, Int?>>? = null

    fun connect() {
        if (vehicle == null) {
            vehicle = runCatching {
                Class.forName("com.ecarx.xui.adaptapi.vehicle.Vehicle")
                    .getMethod("create", Context::class.java)
                    .invoke(null, app)
            }.getOrNull()
        }
        Cs11CarBus.available()
    }

    fun overlayStatus(): Cs11DriveStatus {
        connect()
        val dashboard = invoke(vehicle, "getDashboard")
        val fuelLitres = (invoke(dashboard, "getFuelLevel") as? Number)?.toDouble()
        val fuelFull = (invoke(dashboard, "getFullFuelLevel") as? Number)?.toDouble()
        val speed = Cs11CarBus.getInt("GET_VehSpdIndcd_VehSpdIndcd")?.toDouble()
            ?: (invoke(dashboard, "getVehicleSpeed") as? Number)?.toDouble()
        val doors = listOf(
            "主驾车门" to Cs11CarBus.getInt("GET_DoorDrvrSts"),
            "副驾车门" to Cs11CarBus.getInt("GET_DoorPassSts"),
            "左后车门" to Cs11CarBus.getInt("GET_DoorDrvrReSts"),
            "右后车门" to Cs11CarBus.getInt("GET_DoorPassReSts"),
        )
        lastDoorCodes = doors
        return Cs11DriveStatus(
            available = Cs11CarBus.available() || vehicle != null,
            speedKmh = speed,
            gear = Cs11CarBus.getInt("GET_GearLvrIndcn"),
            fuelLitres = fuelLitres,
            fuelFullLitres = fuelFull,
            fuelLowFlag = flag("GET_FuLvlLoWarn") || flag("GET_FuLvlLoIndcn"),
            tiresKpa = listOf(
                Cs11CarBus.getDouble("GET_TirePAbsltValFrntle_TirepabsltVal1"),
                Cs11CarBus.getDouble("GET_TirePAbsltValFrntRi_TirePAbsltVal1"),
                Cs11CarBus.getDouble("GET_TirePAbsltValReLe_TirePAbsltVal1"),
                Cs11CarBus.getDouble("GET_TirePAbsltValReRi_TirePAbsltVal1"),
            ),
            tireMonitor = listOf(
                Cs11CarBus.getInt("GET_TirePMonData_TirePFrntLe"),
                Cs11CarBus.getInt("GET_TirePMonData_TirePFrntRe"),
                Cs11CarBus.getInt("GET_TirePMonData_TirePReLe"),
                Cs11CarBus.getInt("GET_TirePMonData_TirePReRi"),
            ),
            doorsOpen = doors.filter { Cs11DriveWarnings.doorOpen(it.second) }.map { it.first },
        )
    }

    fun departureState(overlay: Cs11DriveStatus? = null): Cs11DepartureState {
        connect()
        val status = overlay ?: overlayStatus()
        val doors = lastDoorCodes ?: listOf(
            "主驾车门" to Cs11CarBus.getInt("GET_DoorDrvrSts"),
            "副驾车门" to Cs11CarBus.getInt("GET_DoorPassSts"),
            "左后车门" to Cs11CarBus.getInt("GET_DoorDrvrReSts"),
            "右后车门" to Cs11CarBus.getInt("GET_DoorPassReSts"),
        )
        return Cs11DepartureState(
            gear = status.gear,
            doors = doors,
            windows = listOf(
                "主驾车窗" to Cs11CarBus.getInt("GET_WinPosnStsAtDrvr"),
                "副驾车窗" to Cs11CarBus.getInt("GET_WinPosnStsAtPass"),
                "左后车窗" to Cs11CarBus.getInt("GET_WinPosnStsAtDrvrRe"),
                "右后车窗" to Cs11CarBus.getInt("GET_WinPosnStsAtPassRe"),
            ),
            sunroof = Cs11CarBus.getInt("GET_SunRoofPosnSts"),
            hood = Cs11CarBus.getInt("GET_HoodSts"),
            trunk = Cs11CarBus.getInt("GET_TrSts"),
            fuelFlap = Cs11CarBus.getInt("GET_TankFlapSts"),
            tiresKpa = listOf(
                "左前胎压" to status.tiresKpa.getOrNull(0),
                "右前胎压" to status.tiresKpa.getOrNull(1),
                "左后胎压" to status.tiresKpa.getOrNull(2),
                "右后胎压" to status.tiresKpa.getOrNull(3),
            ),
            tireMonitor = listOf(
                "左前胎压" to status.tireMonitor.getOrNull(0),
                "右前胎压" to status.tireMonitor.getOrNull(1),
                "左后胎压" to status.tireMonitor.getOrNull(2),
                "右后胎压" to status.tireMonitor.getOrNull(3),
            ),
            lights = listOf(
                "远光灯" to Cs11CarBus.getInt("GET_BeamHiIndcn"),
                "位置灯" to Cs11CarBus.getInt("GET_LiPosnIndcnDisp"),
                "前雾灯" to Cs11CarBus.getInt("GET_FogIndcnFrnt"),
                "后雾灯" to Cs11CarBus.getInt("GET_FogIndcnReDisp"),
            ),
            fuelLowFlag = status.fuelLowFlag || Cs11DriveWarnings.fuelLow(status),
        )
    }

    fun avmSignals(knownGear: Int?): Cs11AvmSignals {
        connect()
        val radar = RADAR_SIGNALS.mapNotNull { Cs11CarBus.getInt(it) }.filter { it > 0 }.minOrNull() ?: 0
        return Cs11AvmSignals(
            gear = knownGear ?: Cs11CarBus.getInt("GET_GearLvrIndcn") ?: 0,
            indicator = Cs11CarBus.getInt("GET_IndcrSts") ?: 0,
            radarCm = radar,
        )
    }

    private fun flag(name: String): Boolean {
        val value = Cs11CarBus.getInt(name) ?: return false
        return !Cs11VehicleSnapshot.unavailableNumber(value) && value != 0
    }

    private fun invoke(target: Any?, name: String): Any? {
        if (target == null) return null
        return runCatching {
            val key = target.javaClass.name + "#" + name
            val method = synchronized(methods) {
                methods[key] ?: target.javaClass.getMethod(name).also { methods[key] = it }
            }
            method.invoke(target)
        }.getOrNull()
    }

    private companion object {
        val RADAR_SIGNALS = listOf(
            "GET_SnsrParkAssiFrnt_DstOfSnsrInsdLe",
            "GET_SnsrParkAssiFrnt_DstOfSnsrInsdRi",
            "GET_SnsrParkAssiRe_DstOfSnsrInsdLe",
            "GET_SnsrParkAssiRe_DstOfSnsrInsdRi",
        )
    }
}

internal data class Cs11AvmSignals(
    val gear: Int,
    val indicator: Int,
    val radarCm: Int,
)
