package com.smarttoolbox.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.util.DisplayMetrics
import android.view.accessibility.AccessibilityEvent

/**
 * 电脑遥控手机要用的无障碍服务。
 *
 * 电脑发来 input 消息（坐标是 0~1 的比例），这里换算成像素后用 dispatchGesture 点下去，
 * back / home / recents 走 performGlobalAction。用户不开这个服务，电脑就只能看不能点，
 * 界面上会提示去系统设置里打开（不是弹个窗，是真的跳系统设置页）。
 */
class RemoteService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        me = this
    }

    override fun onDestroy() {
        if (me === this) me = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    fun doInput(kind: String, nx: Float, ny: Float, key: String, text: String) {
        when (kind) {
            "tap", "double" -> tap(nx, ny, if (kind == "double") 2 else 1)
            "swipe" -> swipe(nx, ny)
            "key" -> key(key)
            else -> Unit
        }
    }

    private fun dm(): DisplayMetrics {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.getMetrics(m)
        return m
    }

    private fun tap(nx: Float, ny: Float, times: Int) {
        if (Build.VERSION.SDK_INT < 24) return
        val m = dm()
        val x = (nx.coerceIn(0f, 1f) * m.widthPixels)
        val y = (ny.coerceIn(0f, 1f) * m.heightPixels)
        val p = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(p, 0, 60)
        val g = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(g, null, null)
        if (times > 1) {
            // 双击：等第一下走了再补一下
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val p2 = Path().apply { moveTo(x, y) }
                dispatchGesture(
                    GestureDescription.Builder()
                        .addStroke(GestureDescription.StrokeDescription(p2, 0, 60)).build(),
                    null, null
                )
            }, 120)
        }
    }

    /** 横着划一下（当成滚动/返回手势用） */
    private fun swipe(nx: Float, ny: Float) {
        if (Build.VERSION.SDK_INT < 24) return
        val m = dm()
        val x1 = (nx.coerceIn(0f, 1f) * m.widthPixels)
        val y = (ny.coerceIn(0f, 1f) * m.heightPixels)
        val p = Path().apply {
            moveTo(m.widthPixels * 0.8f, y)
            lineTo(x1, y)
        }
        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, 220)).build(),
            null, null
        )
    }

    private fun key(k: String) {
        val action = when (k) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            else -> return
        }
        performGlobalAction(action)
    }

    companion object {
        /** 当前活着的无障碍服务，Link 收到 input 就找它 */
        @Volatile
        var me: RemoteService? = null
    }
}
