package com.shilapi.xcertplay.cs11

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.widget.Toast
import com.shilapi.xcertplay.compat.WorkerThreads
import java.lang.ref.WeakReference

/**
 * Process-wide CS11 cabin poll. It keeps running after an activity pauses so 360 can return
 * when R gear, the turn signal, or close radar ends.
 *
 * Overlay and departure reminders attach to whichever LKDAHPlay screen is in front.
 * One worker thread does the car-bus reads; the old path started a new thread every second.
 */
internal object Cs11CabinWatch {
    fun interface OverlayListener {
        fun onOverlay(model: Cs11DriveOverlayModel, status: Cs11DriveStatus)
    }

    private val main = Handler(Looper.getMainLooper())
    private var reader: Cs11DriveReader? = null
    private var overlayListener: OverlayListener? = null
    private var host = WeakReference<Activity>(null)
    private var app: Context? = null
    private var started = false
    private var lastDepartureDoorOpen = false
    private var lastOverlayModel: Cs11DriveOverlayModel? = null
    private var lastDepartureText = "尚未检查。P 档开门后会核对本车能读到的车窗、天窗、舱盖、胎压和灯光。"
    @Volatile var lastDepartureReminder: String = lastDepartureText
        private set

    fun start(activity: Activity) {
        host = WeakReference(activity)
        app = activity.applicationContext
        if (reader == null) reader = Cs11DriveReader(activity.applicationContext)
        if (!started) {
            started = true
            WorkerThreads.startDaemon("lkdah-cabin") { loop() }
        }
    }

    fun attachOverlay(listener: OverlayListener) {
        overlayListener = listener
        lastOverlayModel = null
    }

    fun detachOverlay(listener: OverlayListener) {
        if (overlayListener === listener) overlayListener = null
    }

    fun currentHost(): Activity? = host.get()

    private fun loop() {
        while (started) {
            pollOnce()
            val interval = Cs11CabinWatchSchedule.intervalMillis(screenOn())
            try {
                Thread.sleep(interval)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
        }
    }

    private fun pollOnce() {
        val activity = host.get() ?: return
        val driveReader = reader ?: return
        val screenOn = screenOn()
        val overlayAttached = overlayListener != null
        val overlayStatus = if (Cs11CabinWatchSchedule.readOverlay(screenOn, overlayAttached)) {
            runCatching { driveReader.overlayStatus() }.getOrNull()
        } else {
            null
        }
        val departure = if (Cs11CabinWatchSchedule.readDeparture(screenOn)) {
            runCatching { driveReader.departureState(overlayStatus) }.getOrNull()
        } else {
            null
        }
        val avm = if (Cs11CabinWatchSchedule.readAvm()) {
            runCatching { driveReader.avmSignals(overlayStatus?.gear) }.getOrNull()
        } else {
            null
        }
        main.post {
            if (avm != null) Cs11AvmWake.tick(activity, avm.gear, avm.indicator, avm.radarCm)
            if (overlayStatus != null) {
                val model = Cs11DriveWarnings.overlay(overlayStatus)
                if (model != lastOverlayModel) {
                    lastOverlayModel = model
                    overlayListener?.onOverlay(model, overlayStatus)
                }
            }
            if (departure != null) handleDeparture(departure)
        }
    }

    @Suppress("DEPRECATION")
    private fun screenOn(): Boolean {
        val context = app ?: return true
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return power?.isScreenOn ?: true
    }

    private fun handleDeparture(state: Cs11DepartureState) {
        val doorOpen = Cs11DepartureCheck.doorOpened(state)
        if (doorOpen && !lastDepartureDoorOpen) {
            val reminder = Cs11DepartureCheck.reminder(state) ?: return
            lastDepartureReminder = reminder
            showReminder(reminder)
        } else if (!doorOpen) {
            lastDepartureReminder = if (state.gear == 0) {
                val issues = Cs11DepartureCheck.issues(state)
                if (issues.isEmpty()) "当前没有离车提醒。" else "驻车检查：" + issues.joinToString("、")
            } else {
                "离车检查在 P 档开门时触发。只读取，不写车窗或门锁。"
            }
        }
        lastDepartureDoorOpen = doorOpen
    }

    private fun showReminder(reminder: String) {
        val activity = host.get()
        if (activity == null || activity.isFinishing) {
            return
        }
        runCatching {
            AlertDialog.Builder(activity)
                .setTitle("离车检查")
                .setMessage(reminder + "\n\n只读取车上信号，不会关窗或锁车。")
                .setPositiveButton("知道了", null)
                .show()
        }.onFailure {
            Toast.makeText(activity, reminder, Toast.LENGTH_LONG).show()
        }
    }
}
