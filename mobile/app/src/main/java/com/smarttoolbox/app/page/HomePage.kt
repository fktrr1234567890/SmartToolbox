package com.smarttoolbox.app.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.widget.FrameLayout
import com.smarttoolbox.app.net.Link
import com.smarttoolbox.app.ui.FeatureCard
import com.smarttoolbox.app.ui.UiTheme

/**
 * 板块一：首页。6 个真功能入口，第一个做完的功能是「PC 与手机 互联」。
 * 只有这一页有左上角抽屉入口。
 *
 * 入口名（跟电脑端面板的页签对得上）：
 *   传文件 / 投屏 / 遥控 / 绑定设备 / 格式转换 / 连接记录
 */
class HomePage(context: Context) : FrameLayout(context) {

    var onOpenDrawer: (() -> Unit)? = null
    /** 点功能时回给外面的壳：feat:transfer、feat:screen… */
    var onFeature: ((String) -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private val drawerHit = RectF()
    private var drawerPressed = false
    private val cards = ArrayList<FeatureCard>()

    private val items = listOf(
        Triple("传文件", "手机↔电脑双向传，落地前自动转成通用格式", "feat:transfer"),
        Triple("投屏", "手机投到电脑、电脑投到手机，都能看", "feat:screen"),
        Triple("遥控", "点手机操作电脑，点电脑操作手机", "feat:remote"),
        Triple("绑定设备", "六位配对码，或同一 Wi-Fi 自动发现", "feat:pair"),
        Triple("格式转换", "收进来的图/音/视频当场转成能直接打开的", "feat:conv"),
        Triple("连接记录", "谁连过、传了什么、什么时候", "feat:log")
    )

    init {
        setWillNotDraw(false)
        drawerHit.set(
            16f * density, 30f * density,
            16f * density + 44f * density, 30f * density + 44f * density
        )
        for (it in items) {
            val c = FeatureCard(context)
            c.title = it.first
            c.subtitle = it.second
            c.onTap = { onFeature?.invoke(it.third) }
            cards.add(c)
            addView(c)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(UiTheme.BG)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(
            width * 0.85f, -height * 0.15f, height * 0.55f,
            intArrayOf(0x22C8332B, 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.6f, glow)

        val left = 20f * density
        UiTheme.text(canvas, "首页", left + 52f * density, 68f * density, 26f * density, UiTheme.TEXT, true)
        UiTheme.text(canvas, "智能工具箱 · 让功能变为免费", left, 94f * density, 12.5f * density, UiTheme.SUB)

        // 一行在线状态：连上电脑就显示电脑名字
        val st = if (Link.connected) "已连上 " + Link.pcName else "还没连电脑，点「绑定设备」就能连"
        UiTheme.text(canvas, st, left, 112f * density, 11f * density, 0xFF6B7A90.toInt())

        UiTheme.text(canvas, "功能入口", left, 148f * density, 11f * density, 0xFF7C89A0.toInt(), true, 0, 0.12f)

        // 汉堡
        val r = drawerHit
        UiTheme.fillRound(
            canvas, r.left, r.top, r.right, r.bottom, 14f * density,
            if (drawerPressed) UiTheme.CARD_2 else UiTheme.CARD
        )
        UiTheme.strokeRound(
            canvas, r.left + 1f, r.top + 1f, r.right - 1f, r.bottom - 1f,
            14f * density, UiTheme.STROKE, 1f * density
        )
        for (i in -1..1) {
            val yy = r.centerY() + i * 5.5f * density
            UiTheme.line(
                canvas, r.centerX() - 8f * density, yy, r.centerX() + 8f * density, yy,
                UiTheme.TEXT, 1.8f * density
            )
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val pad = 20f * density
        val gap = 12f * density
        val cols = 2
        val btnW = (width - pad * 2 - gap * (cols - 1)) / cols
        val btnH = UiTheme.dp(context, UiTheme.BTN_H)
        val y = 166f * density
        cards.forEachIndexed { i, c ->
            val col = i % cols
            val row = i / cols
            val x = pad + col * (btnW + gap)
            val top = y + row * (btnH + gap)
            c.layout(x.toInt(), top.toInt(), (x + btnW).toInt(), (top + btnH).toInt())
        }
    }

    /** 连上/断开时刷一下顶部的状态字 */
    fun refreshState() {
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (drawerHit.contains(event.x, event.y)) {
                drawerPressed = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> if (drawerPressed) {
                drawerPressed = false
                invalidate()
                if (drawerHit.contains(event.x, event.y)) onOpenDrawer?.invoke()
                return true
            }
            MotionEvent.ACTION_CANCEL -> if (drawerPressed) {
                drawerPressed = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
