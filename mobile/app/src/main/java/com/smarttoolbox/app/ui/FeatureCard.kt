package com.smarttoolbox.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * 首页那种「已经做完的真功能」的方块卡片：左上角一个红色小方块图标，
 * 下面是标题和一句说明，点一下进对应界面。
 * 跟「未完成」占位按钮长得像但不同：这个是有真名字、能点进去的。
 */
class FeatureCard(context: Context) : View(context) {

    var title: String = ""
        set(v) {
            field = v
            invalidate()
        }

    var subtitle: String = ""
        set(v) {
            field = v
            invalidate()
        }

    var onTap: (() -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private var pressed = false

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, UiTheme.dp(context, UiTheme.BTN_H).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val r = UiTheme.dp(context, UiTheme.BTN_RADIUS)
        val w = width.toFloat()
        val h = height.toFloat()

        UiTheme.fillRound(canvas, 0f, 0f, w, h, r, if (pressed) UiTheme.CARD_2 else UiTheme.CARD)
        UiTheme.strokeRound(canvas, 1f, 1f, w - 1f, h - 1f, r, UiTheme.STROKE, 1.5f * density)

        // 左上角的红色图标块 + 一个白色小图形（画一个「工具」的样子：横杠加一点）
        val bx = 16f * density
        val by = 16f * density
        val bs = 30f * density
        UiTheme.fillRound(canvas, bx, by, bx + bs, by + bs, 9f * density, UiTheme.ACCENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFFFFFFF.toInt()
        p.strokeWidth = 2f * density
        p.strokeCap = Paint.Cap.ROUND
        UiTheme.line(canvas, bx + 8f * density, by + 14f * density, bx + bs - 8f * density, by + 14f * density, 0xFFFFFFFF.toInt(), 2f * density)
        UiTheme.line(canvas, bx + 8f * density, by + 21f * density, bx + bs - 14f * density, by + 21f * density, 0xFFFFFFFF.toInt(), 2f * density)
        canvas.drawCircle(bx + bs - 9f * density, by + 21f * density, 2.2f * density, p)

        // 文字
        val tx = bx + bs + 12f * density
        UiTheme.text(canvas, title, tx, by + 15f * density, 14f * density, UiTheme.TEXT, true)
        UiTheme.text(canvas, subtitle, tx, by + 34f * density, 10.5f * density, UiTheme.SUB)

        // 右上角的箭头
        val ax = w - 20f * density
        val ay = h / 2f
        UiTheme.line(canvas, ax - 4f * density, ay - 5f * density, ax + 1.5f * density, ay, UiTheme.SUB, 1.8f * density)
        UiTheme.line(canvas, ax + 1.5f * density, ay, ax - 4f * density, ay + 5f * density, UiTheme.SUB, 1.8f * density)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                pressed = false
                invalidate()
                if (event.x >= 0 && event.y >= 0 && event.x <= width && event.y <= height) {
                    onTap?.invoke()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
