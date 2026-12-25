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
 * 板块一：首页。跟电脑端一致——互联收成一张「功能面板」卡，
 * 后面跟「超级下载」「音为有你」两张。只有这一页有左上角抽屉入口。
 * 入口：feat:panel / feat:download / feat:sound
 */
class HomePage(context: Context) : FrameLayout(context) {

    var onOpenDrawer: (() -> Unit)? = null
    var onFeature: ((String) -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private val drawerHit = RectF()
    private var drawerPressed = false
    private val cards = ArrayList<FeatureCard>()

    private val items = listOf(
        Triple("功能面板", "互联（两种绑定）· 传文件 · 投屏 · 遥控 · 连接记录", "feat:panel"),
        Triple("超级下载", "给个链接就下，先探清晰度和大小，再全速拉", "feat:download"),
        Triple("音为有你", "音视频修复、转格式、器乐分离 · 点一下打开", "feat:sound")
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

        val st = if (Link.connected) "已连上 " + Link.pcName else "还没连电脑，点「功能面板 → 绑定」就能连"
        UiTheme.text(canvas, st, left, 112f * density, 11f * density, 0xFF6B7A90.toInt())
        UiTheme.text(canvas, "功能入口", left, 148f * density, 11f * density, 0xFF7C89A0.toInt(), true, 0, 0.12f)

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
        val btnW = width - pad * 2
        val btnH = UiTheme.dp(context, UiTheme.BTN_H)
        val y = 166f * density
        cards.forEachIndexed { i, c ->
            val top = y + i * (btnH + gap)
            c.layout(pad.toInt(), top.toInt(), (pad + btnW).toInt(), (top + btnH).toInt())
        }
    }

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
