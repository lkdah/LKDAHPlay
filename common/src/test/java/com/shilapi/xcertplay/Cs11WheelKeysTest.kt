package com.shilapi.xcertplay

import android.view.KeyEvent
import com.shilapi.xcertplay.cs11.Cs11WheelKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Cs11WheelKeysTest {
    @Test
    fun defaultMediaKeysStayOnTheMediaAction() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(Cs11WheelKeys.ACTION_MEDIA, Cs11WheelKeys.actionFor(context, KeyEvent.KEYCODE_MEDIA_NEXT))
    }

    @Test
    fun aRemappedKeyIsConsumedAndAMediaKeyIsNot() {
        val context = RuntimeEnvironment.getApplication()
        Cs11WheelKeys.save(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, Cs11WheelKeys.ACTION_VEHICLE)
        val remapped = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        var seen = ""
        assertTrue(Cs11WheelKeys.consume(context, remapped) { seen = it })
        assertEquals(Cs11WheelKeys.ACTION_VEHICLE, seen)

        val media = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_NEXT)
        assertFalse(Cs11WheelKeys.consume(context, media) { })
    }

    @Test
    fun wheelActionsIncludeTheDriveModes() {
        val labels = Cs11WheelKeys.ACTIONS.map { it.second }
        assertTrue(labels.contains("舒适模式"))
        assertTrue(labels.contains("经济模式"))
        assertTrue(labels.contains("运动模式"))
        assertTrue(labels.contains("转向轻"))
        assertTrue(labels.contains("ESC 运动开"))
    }
}
