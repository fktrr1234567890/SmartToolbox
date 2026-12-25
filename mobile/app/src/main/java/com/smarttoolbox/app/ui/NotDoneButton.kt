package com.smarttoolbox.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * 统一占位按钮：所有按钮上显示的字都只有「未完成」。
 * 样子是深色圆角卡片 + 左边一条主题红竖条，跟整体深蓝 + 红的主色对齐。
 */
class NotDoneButton(context: Context) : View(context) {

    var onTap: (() -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private var pressed = false
    private val label = "未完成"

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = UiTheme.dp(context, UiTheme.BTN_H).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val r = UiTheme.dp(context, UiTheme.BTN_RADIUS)
        val w = width.toFloat()
        val h = height.toFloat()

        // 卡片底
        UiTheme.fillRound(canvas, 0f, 0f, w, h, r, if (pressed) UiTheme.CARD_2 else UiTheme.CARD)
        UiTheme.strokeRound(canvas, 1f, 1f, w - 1f, h - 1f, r, UiTheme.STROKE, 1.5f * density)

        // 左边主题红竖条
        val barW = 4f * density
        val barH = 26f * density
        UiTheme.fillRound(
            canvas, 16f * density, (h - barH) / 2f, 16f * density + barW, (h + barH) / 2f,
            barW / 2f, UiTheme.ACCENT
        )

        // 中间的字
        val size = 15f * density
        val tw = UiTheme.textWidth(label, size, true)
        UiTheme.text(
            canvas, label, (w - tw) / 2f + 8f * density, h / 2f - (size * 0.34f),
            size, UiTheme.TEXT, true
        )

        // 右侧一个淡淡的箭头，暗示“点了会进下一步”（还没做完）
        val ax = w - 26f * density
        val ay = h / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = UiTheme.SUB
        val p = android.graphics.Path()
        p.moveTo(ax - 4f * density, ay - 5f * density)
        p.lineTo(ax + 1.5f * density, ay)
        p.lineTo(ax - 4f * density, ay + 5f * density)
        canvas.drawPath(p, paint)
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
                if (event.x >= 0 && event.x <= width && event.y >= 0 && event.y <= height) {
                    performClick()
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

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
