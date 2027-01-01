package com.shilapi.xcertplay.cs11

import android.os.IBinder
import android.util.Log
import java.lang.reflect.Method

/** Shared binder access to the CS11 `carsignal` service found on firmware 19.01.12. */
internal object Cs11CarBus {
    @Volatile private var signals: Any? = null
    private val getters = HashMap<String, Method>()

    fun manager(): Any? {
        signals?.let { return it }
        val bound = bind()
        signals = bound
        return bound
    }

    fun available(): Boolean = manager() != null

    fun getInt(name: String): Int? = (invoke(name) as? Number)?.toInt()

    fun getDouble(name: String): Double? = (invoke(name) as? Number)?.toDouble()

    fun setChar(name: String, value: Int): Boolean {
        val target = manager() ?: return false
        return runCatching {
            target.javaClass.getMethod(name, Char::class.javaPrimitiveType).invoke(target, value.toChar())
            Log.i(TAG, "$name($value) sent")
            true
        }.getOrElse {
            Log.w(TAG, "$name failed", it)
            false
        }
    }

    private fun invoke(name: String): Any? {
        val target = manager() ?: return null
        return runCatching { getter(target, name).invoke(target) }.getOrNull()
    }

    private fun getter(target: Any, name: String): Method {
        synchronized(getters) {
            getters[name]?.let { return it }
            val method = target.javaClass.getMethod(name)
            getters[name] = method
            return method
        }
    }

    private fun bind(): Any? = runCatching {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "carsignal") as? IBinder ?: return null
        Class.forName("ecarx.arccore.carsignalcommon.ICarSignalManager\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder)
    }.getOrNull()

    private const val TAG = "LKDAHPlay-Bus"
}
