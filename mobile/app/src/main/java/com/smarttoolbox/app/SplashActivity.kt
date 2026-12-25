package com.smarttoolbox.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView

/**
 * 启动界面：进来先停约 2 秒，显示应用图标 + 一行字「让功能变为免费」，然后进主界面。
 * 图标是矢量 drawable，不读图片文件；停留时长改 SPLASH_MS 就行。
 */
class SplashActivity : Activity() {

    companion object {
        /** 停留时长（毫秒），2000 = 约两秒 */
        const val SPLASH_MS = 2000L
    }

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val icon = findViewById<View>(R.id.splash_icon)
        val slogan = findViewById<TextView>(R.id.splash_slogan)

        // 淡入：图标先来，字稍晚一点点
        icon.alpha = 0f
        slogan.alpha = 0f
        icon.animate().alpha(1f).setDuration(320L).start()
        slogan.animate().alpha(1f).setDuration(420L).setStartDelay(120L).start()

        handler.postDelayed({ enterMain() }, SPLASH_MS)
    }

    private fun enterMain() {
        if (isFinishing) return
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
