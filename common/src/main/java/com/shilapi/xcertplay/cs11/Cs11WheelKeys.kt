package com.shilapi.xcertplay.cs11

import android.content.Context
import android.view.KeyEvent

/**
 * In-app steering-wheel remapping for the CS11.
 *
 * The 2026-12-31 probe only captured play/pause, previous and next. Other wheel keys can be learned
 * by pressing them on this page. Remaps apply while LKDAHPlay is in the foreground or receiving the
 * 4.4 MEDIA_BUTTON broadcast. This does not rewrite the factory key table the way HYWebview does.
 */
internal object Cs11WheelKeys {
    const val ACTION_MEDIA = "media"
    const val ACTION_VEHICLE = "vehicle"
    const val ACTION_TOOLS = "tools"
    const val ACTION_HOME = "home"
    const val ACTION_CARPLAY = "carplay"
    const val ACTION_BACK = "back"
    const val ACTION_AVM = "avm"
    const val ACTION_COMFORT = "comfort"
    const val ACTION_ECO = "eco"
    const val ACTION_SPORT = "sport"
    const val ACTION_ESC_ON = "esc_on"
    const val ACTION_ESC_OFF = "esc_off"
    const val ACTION_STEER_LIGHT = "steer_light"
    const val ACTION_STEER_MID = "steer_mid"
    const val ACTION_STEER_HEAVY = "steer_heavy"

    val ACTIONS = listOf(
        ACTION_MEDIA to "默认媒体",
        ACTION_VEHICLE to "打开车况",
        ACTION_TOOLS to "打开工具箱",
        ACTION_HOME to "回到首页",
        ACTION_CARPLAY to "打开 CarPlay",
        ACTION_BACK to "返回",
        ACTION_AVM to "打开 360",
        ACTION_COMFORT to "舒适模式",
        ACTION_ECO to "经济模式",
        ACTION_SPORT to "运动模式",
        ACTION_ESC_ON to "ESC 运动开",
        ACTION_ESC_OFF to "ESC 运动关",
        ACTION_STEER_LIGHT to "转向轻",
        ACTION_STEER_MID to "转向中",
        ACTION_STEER_HEAVY to "转向重",
    )

    @Volatile var learning = false
    @Volatile var lastLearnedCode: Int? = null

    fun actionFor(context: Context, keyCode: Int): String =
        prefs(context).getString(key(keyCode), ACTION_MEDIA) ?: ACTION_MEDIA

    fun save(context: Context, keyCode: Int, action: String) {
        prefs(context).edit().putString(key(keyCode), action).apply()
        val known = learned(context).toMutableSet()
        known += keyCode
        prefs(context).edit().putString("learned", known.joinToString(",")).apply()
    }

    fun learned(context: Context): List<Int> {
        val stored = prefs(context).getString("learned", "85,87,88").orEmpty()
        return stored.split(',').mapNotNull { it.toIntOrNull() }.distinct()
    }

    fun label(keyCode: Int): String = when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "播放/暂停"
        KeyEvent.KEYCODE_MEDIA_NEXT -> "下一首"
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "上一首"
        KeyEvent.KEYCODE_MEDIA_PLAY -> "播放"
        KeyEvent.KEYCODE_MEDIA_PAUSE -> "暂停"
        else -> "按键 $keyCode"
    }

    fun actionLabel(action: String): String =
        ACTIONS.firstOrNull { it.first == action }?.second ?: action

    /** True when this press was consumed by learn mode or a non-media remap. */
    fun consume(context: Context, event: KeyEvent, run: (String) -> Unit): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) {
            return learning || actionFor(context, event.keyCode) != ACTION_MEDIA
        }
        if (learning) {
            lastLearnedCode = event.keyCode
            save(context, event.keyCode, actionFor(context, event.keyCode))
            learning = false
            run("learned")
            return true
        }
        val action = actionFor(context, event.keyCode)
        if (action == ACTION_MEDIA) return false
        run(action)
        return true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("lkdah_wheel", Context.MODE_PRIVATE)

    private fun key(keyCode: Int) = "key_$keyCode"
}
