package com.smarttoolbox.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** 主界面占位：换成你真正的功能页就行，启动页只认这个类名 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "智能工具箱"
            textSize = 20f
            setPadding(60, 120, 60, 60)
        }
        setContentView(tv)
    }
}
