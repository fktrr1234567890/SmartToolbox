package com.smarttoolbox.app.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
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
 * 板块一：首页。顶部一块渐变主视觉 + 连接状态胶囊 + 渐隐分割线，
 * 下面三张功能卡。只有这一页有左上角抽屉入口。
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

        // 顶部主视觉：斜向渐变卡 + 高光 + 主题红细条，比纯底色有层次
        val hero = RectF(14f * density, 12f * density, width - 14f * density, 158f * density)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        heroPaint.shader = LinearGradient(
            hero.left, hero.top, hero.right, hero.bottom,
            intArrayOf(0xFF1D2839.toInt(), 0xFF141D2B.toInt(), UiTheme.BG_DEEP),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(hero, 24f * density, 24f * density, heroPaint)
        val shine = Paint(Paint.ANTI_ALIAS_FLAG)
        shine.shader = LinearGradient(
            hero.left, hero.bottom, hero.right, hero.top,
            intArrayOf(0x00FFFFFF, 0x12FFFFFF), floatArrayOf(0.35f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(hero, 24f * density, 24f * density, shine)
        UiTheme.strokeRound(
            canvas, hero.left, hero.top, hero.right, hero.bottom,
            24f * density, 0x2EFFFFFF, 1f * density
        )
        UiTheme.fillRound(
            canvas, hero.left + 14f * density, hero.top + 20f * density,
            hero.left + 18.5f * density, hero.top + 48f * density,
            2.5f * density, UiTheme.ACCENT
        )

        val left = 20f * density
        UiTheme.text(canvas, "首页", left + 52f * density, 68f * density, 26f * density, UiTheme.TEXT, true)
        UiTheme.text(canvas, "智能工具箱 · 让功能变为免费", left, 94f * density, 12.5f * density, UiTheme.SUB)

        // 连接状态做成一枚小胶囊：绿点=已连，灰点=未连
        val st = if (Link.connected) "已连上 " + Link.pcName else "还没连电脑，点「功能面板 → 绑定」就能连"
        val stSize = 10.5f * density
        val stW = UiTheme.textWidth(st, stSize) + 34f * density
        val pillL = left
        val pillT = 100f * density
        UiTheme.fillRound(
            canvas, pillL, pillT, pillL + stW, pillT + 22f * density, 11f * density,
            if (Link.connected) 0x2E3FBF7F else UiTheme.CARD
        )
        UiTheme.fillRound(
            canvas, pillL + 10f * density, pillT + 8.5f * density,
            pillL + 15f * density, pillT + 13.5f * density, 2.5f * density,
            if (Link.connected) 0xFF4FD08A.toInt() else UiTheme.MUTED
        )
        UiTheme.text(
            canvas, st, pillL + 22f * density, pillT + 15f * density, stSize,
            if (Link.connected) UiTheme.TEXT else UiTheme.SUB
        )

        // 「功能入口」小标题 + 一条往右渐隐的分割线
        val secY = 148f * density
        UiTheme.text(canvas, "功能入口", left, secY, 11f * density, 0xFF7C89A0.toInt(), true, 0, 0.12f)
        val dx = left + UiTheme.textWidth("功能入口", 11f * density, true) + 12f * density
        if (width > dx) {
            val dl = Paint(Paint.ANTI_ALIAS_FLAG)
            dl.shader = LinearGradient(
                dx, 0f, width - left, 0f,
                intArrayOf(0x33FFFFFF, 0x00FFFFFF), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
            )
            dl.strokeWidth = 1f * density
            canvas.drawLine(dx, secY - 4f * density, width - left, secY - 4f * density, dl)
        }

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
