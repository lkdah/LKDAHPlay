package com.shilapi.xcertplay.cs11

import android.content.Context
import android.util.Log
import java.lang.reflect.Proxy

/**
 * Asks the CS11 hard-key service to deliver wheel keys to this app.
 *
 * This is the third-party equivalent of rewriting the factory key table: the car still owns the
 * physical keys, and LKDAHPlay intercepts the codes it has learned.
 */
internal object Cs11HardKeys {
    private var manager: Any? = null
    private var listener: Any? = null

    fun start(context: Context, onKey: (Int) -> Unit) {
        stop()
        val app = context.applicationContext
        val mgr = runCatching {
            Class.forName("ecarx.app.HardKeyManager").getMethod("get", Context::class.java).invoke(null, app)
        }.getOrNull() ?: return
        val listenerType = mgr.javaClass.methods
            .firstOrNull { it.name == "requestKeysInterception" }
            ?.parameterTypes
            ?.getOrNull(1) ?: return
        val proxy = Proxy.newProxyInstance(listenerType.classLoader, arrayOf(listenerType)) { _, method, args ->
            val code = (args?.getOrNull(0) as? Number)?.toInt()
            if (code != null && (method.name.contains("Press") || method.name.contains("Key") || method.name == "onKeyEvent")) {
                onKey(code)
            }
            true
        }
        val codes = Cs11WheelKeys.learned(app).toIntArray()
        runCatching {
            mgr.javaClass.getMethod("requestKeysInterception", IntArray::class.java, listenerType)
                .invoke(mgr, codes, proxy)
            manager = mgr
            listener = proxy
            Log.i(TAG, "hard key intercept requested codes=${codes.joinToString()}")
        }.onFailure { Log.w(TAG, "hard key intercept unavailable", it) }
    }

    fun stop() {
        val mgr = manager ?: return
        val current = listener ?: return
        runCatching {
            mgr.javaClass.methods.first { it.name == "abandonKeysInterception" }.invoke(mgr, current)
        }
        manager = null
        listener = null
    }

    private const val TAG = "LKDAHPlay-HardKey"
}
