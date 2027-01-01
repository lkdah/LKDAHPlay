package com.shilapi.xcertplay.cs11

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Small CarPlay driving strip: speed, gear, fuel, four tyres, and door / low-tyre / low-fuel
 * warnings. It is wrap-content so the CarPlay surface stays uncovered.
 */
internal class Cs11DriveOverlay(context: Context) : LinearLayout(context) {
    private val speedView: TextView
    private val fuelView: TextView
    private val tireView: TextView
    private val warningView: TextView
    private var lastModel: Cs11DriveOverlayModel? = null

    init {
        orientation = VERTICAL
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = GradientDrawable().apply {
            setColor(Color.argb(180, 0, 0, 0))
            cornerRadius = dp(10).toFloat()
        }
        isClickable = false
        isFocusable = false
        fun line(size: Float, bold: Boolean = false) = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = size
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            isClickable = false
            isFocusable = false
        }
        speedView = line(16f, true)
        fuelView = line(13f)
        tireView = line(13f)
        warningView = line(13f, true).apply { setTextColor(Color.rgb(255, 196, 72)) }
        addView(speedView)
        addView(fuelView)
        addView(tireView)
        addView(warningView)
        bind(
            Cs11DriveOverlayModel("—  —", "油 —", "胎 — — — —", null, false, false, false),
        )
    }

    fun bind(model: Cs11DriveOverlayModel) {
        if (model == lastModel) return
        lastModel = model
        speedView.text = model.speedLine
        fuelView.text = model.fuelLine
        fuelView.setTextColor(if (model.fuelLow) Color.rgb(255, 196, 72) else Color.WHITE)
        tireView.text = model.tireLine
        tireView.setTextColor(if (model.tireLow) Color.rgb(255, 196, 72) else Color.WHITE)
        if (model.warningLine == null) {
            warningView.visibility = GONE
            warningView.text = ""
        } else {
            warningView.visibility = VISIBLE
            warningView.text = model.warningLine
        }
    }
}
