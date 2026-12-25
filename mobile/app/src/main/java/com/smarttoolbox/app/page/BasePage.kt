package com.smarttoolbox.app.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.widget.FrameLayout
import com.smarttoolbox.app.ui.NotDoneButton
import com.smarttoolbox.app.ui.UiTheme

/**
 * 四个板块的公共骨架：上面是标题 + 说明，下面是「未完成」按钮网格。
 * 抽屉入口（左上角三道杠）只在需要的那一个板块出现，由 withDrawer 控制，不是所有板块都有。
 */
abstract class BasePage(
    context: Context,
    private val title: String,
    private val subtitle: String,
    buttonCount: Int,
    private val withDrawer: Boolean
) : FrameLayout(context) {

    var onOpenDrawer: (() -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private val buttons = ArrayList<NotDoneButton>()
    private val drawerHit = RectF()
    private var drawerPressed = false

    init {
        setWillNotDraw(false)
        if (withDrawer) {
            drawerHit.set(
                16f * density, 30f * density,
                16f * density + 44f * density, 30f * density + 44f * density
            )
        }
        for (i in 0 until buttonCount) {
            val b = NotDoneButton(context)
            buttons.add(b)
            addView(b)
        }
    }

    /** 标题下方的一句提示，子类可以换掉 */
    protected open fun hint(): String = "这一版的按钮统一显示「未完成」，功能接上就会换成真的名字"

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 背景：深蓝 + 顶部一层很淡的光，避免整屏死黑
        canvas.drawColor(UiTheme.BG)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = android.graphics.RadialGradient(
            width * 0.85f, -height * 0.15f, height * 0.55f,
            intArrayOf(0x22C8332B, 0x00000000), floatArrayOf(0f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.6f, glow)

        val left = 20f * density

        // 标题
        UiTheme.text(
            canvas, title, left + (if (withDrawer) 52f * density else 0f), 68f * density,
            26f * density, UiTheme.TEXT, true
        )
        // 说明
        UiTheme.text(
            canvas, subtitle, left, 94f * density, 12.5f * density, UiTheme.SUB, false
        )
        UiTheme.text(
            canvas, hint(), left, 112f * density, 11f * density, 0xFF6B7A90.toInt(), false
        )

        // 小标题
        UiTheme.text(
            canvas, "功能入口", left, 148f * density, 11f * density,
            0xFF7C89A0.toInt(), true, 0, 0.12f
        )

        // 抽屉入口（三道杠）
        if (withDrawer) {
            val r = drawerHit
            UiTheme.fillRound(
                canvas, r.left, r.top, r.right, r.bottom, 14f * density,
                if (drawerPressed) UiTheme.CARD_2 else UiTheme.CARD
            )
            UiTheme.strokeRound(
                canvas, r.left + 1f, r.top + 1f, r.right - 1f, r.bottom - 1f,
                14f * density, UiTheme.STROKE, 1f * density
            )
            val cx = r.centerX()
            val cy = r.centerY()
            val half = 8f * density
            for (i in -1..1) {
                val yy = cy + i * 5.5f * density
                UiTheme.line(canvas, cx - half, yy, cx + half, yy, UiTheme.TEXT, 1.8f * density)
            }
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val pad = 20f * density
        val gap = 12f * density
        val cols = 2
        val btnW = (width - pad * 2 - gap * (cols - 1)) / cols
        val btnH = UiTheme.dp(context, UiTheme.BTN_H)
        var y = 162f * density
        var i = 0
        for (btn in buttons) {
            val col = i % cols
            val row = i / cols
            val x = pad + col * (btnW + gap)
            val top = y + row * (btnH + gap)
            btn.layout(x.toInt(), top.toInt(), (x + btnW).toInt(), (top + btnH).toInt())
            i++
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!withDrawer) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (drawerHit.contains(event.x, event.y)) {
                    drawerPressed = true
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP -> {
                if (drawerPressed) {
                    drawerPressed = false
                    invalidate()
                    if (drawerHit.contains(event.x, event.y)) onOpenDrawer?.invoke()
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (drawerPressed) {
                    drawerPressed = false
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    /** 页面底部的留白 = 底部栏高度，别让按钮被毛玻璃挡住 */
    fun bottomInset(): Float = UiTheme.dp(context, UiTheme.BAR_H) + 24f * density

    protected fun contentBottom(): Float = height - bottomInset()
}
