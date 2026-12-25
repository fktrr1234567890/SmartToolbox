package com.smarttoolbox.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/**
 * 左侧抽屉：只有第一个板块能拉出来（其他板块不给入口）。
 * 结构是「遮罩 + 面板」，面板从左边滑进来，点遮罩、点面板里的条目、按返回键都能关。
 * 面板上每个条目都只显示「未完成」。
 */
class SideDrawer(context: Context) : FrameLayout(context) {

    companion object {
        const val ROW_COUNT = 4
    }

    var onClose: (() -> Unit)? = null

    private val density = context.resources.displayMetrics.density
    private val panel = PanelView(context)
    private val scrim = View(context)

    private var opened = false
    private var panelWidth = 0

    init {
        scrim.setBackgroundColor(0xBE000000.toInt())
        scrim.alpha = 0f
        addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(panel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        scrim.setOnClickListener { close() }
        panel.onRowTap = { close() }

        visibility = GONE
    }

    val isOpened: Boolean get() = opened

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        panelWidth = (w * 0.78f).toInt().coerceAtMost((300 * density).toInt())
        panel.layoutParams = LayoutParams(panelWidth, LayoutParams.MATCH_PARENT)
        panel.translationX = if (opened) 0f else -panelWidth.toFloat()
    }

    fun open() {
        if (opened) return
        opened = true
        visibility = VISIBLE
        scrim.animate().alpha(1f).setDuration(220).start()
        panel.translationX = -panelWidth.toFloat()
        panel.animate().translationX(0f).setDuration(260).start()
    }

    fun close() {
        if (!opened) return
        opened = false
        scrim.animate().alpha(0f).setDuration(200).start()
        panel.animate().translationX(-panelWidth.toFloat()).setDuration(220)
            .withEndAction {
                visibility = GONE
                onClose?.invoke()
            }.start()
    }

    fun toggle() {
        if (opened) close() else open()
    }

    /** 抽屉面板本体，全自绘 */
    private class PanelView(context: Context) : View(context) {

        var onRowTap: (() -> Unit)? = null

        private val density = context.resources.displayMetrics.density
        private val rows = ArrayList<RectF>()
        private var downRow = -1

        init {
            isClickable = true
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val radius = 26f * density
            rows.clear()

            // 面板底：右侧圆角的深色玻璃
            val p = Path()
            p.addRoundRect(
                RectF(0f, 0f, w, h), floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f),
                Path.Direction.CW
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0xFF1A2537.toInt(), UiTheme.BG_DEEP),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(p, paint)
            paint.shader = null

            // 右侧高光边
            UiTheme.line(canvas, w - 1f, 2f, w - 1f, h - 2f, UiTheme.GLASS_LINE, 1f * density)

            val left = 22f * density

            // 顶上那只工具箱徽标（跟应用图标同一只箱子）
            val bs = 44f * density
            val bx = left
            val by = 34f * density
            UiTheme.fillRound(canvas, bx, by, bx + bs, by + bs, 12f * density, UiTheme.ACCENT)
            UiTheme.strokeRound(
                canvas, bx + bs * 0.2f, by + bs * 0.30f,
                bx + bs * 0.8f, by + bs * 0.62f, 3f * density, 0xFFFFFFFF.toInt(), 2f * density
            )
            UiTheme.fillRound(
                canvas, bx + bs * 0.18f, by + bs * 0.52f,
                bx + bs * 0.82f, by + bs * 0.78f, 3f * density, 0xFFFFFFFF.toInt()
            )

            // 标题 + 版本
            val tx = bx + bs + 12f * density
            UiTheme.text(canvas, "智能工具箱", tx, 58f * density, 19f * density, UiTheme.TEXT, true)
            UiTheme.text(canvas, "v1.0.0 · 未完成版", tx, 78f * density, 11f * density, UiTheme.SUB, false)

            // 分隔线
            UiTheme.line(canvas, left, 94f * density, w - left, 94f * density, UiTheme.STROKE, 1f * density)

            // 分组标题
            UiTheme.text(canvas, "全部功能", left, 114f * density, 11f * density, 0xFF7C89A0.toInt(), true)

            // 条目：全是「未完成」，地方不够就少放几行
            var y = 132f * density
            val rowH = 56f * density
            val gap = 10f * density
            val cardTop = h - 40f * density - 110f * density
            val fit = ((cardTop - 16f * density - y) / (rowH + gap)).toInt()
            val rowCount = fit.coerceIn(1, ROW_COUNT)

            for (i in 0 until rowCount) {
                val r = RectF(left, y, w - left, y + rowH)
                rows.add(r)
                val pressed = i == downRow
                UiTheme.fillRound(
                    canvas, r.left, r.top, r.right, r.bottom, 14f * density,
                    if (pressed) UiTheme.CARD_2 else UiTheme.CARD
                )
                UiTheme.strokeRound(
                    canvas, r.left + 1f, r.top + 1f, r.right - 1f, r.bottom - 1f,
                    14f * density, UiTheme.STROKE, 1f * density
                )
                // 左边小圆点
                val dotX = r.left + 20f * density
                val cy = r.centerY()
                UiTheme.fillRound(
                    canvas, dotX - 3f * density, cy - 3f * density,
                    dotX + 3f * density, cy + 3f * density, 3f * density, UiTheme.ACCENT
                )
                UiTheme.text(
                    canvas, "未完成", r.left + 34f * density, cy + 5f * density,
                    14f * density, UiTheme.TEXT, true
                )
                // 右侧箭头
                val ax = r.right - 22f * density
                val path = Path()
                path.moveTo(ax - 4f * density, cy - 5f * density)
                path.lineTo(ax + 1.5f * density, cy)
                path.lineTo(ax - 4f * density, cy + 5f * density)
                val ap = Paint(Paint.ANTI_ALIAS_FLAG)
                ap.style = Paint.Style.STROKE
                ap.strokeWidth = 1.8f * density
                ap.strokeCap = Paint.Cap.ROUND
                ap.color = UiTheme.SUB
                canvas.drawPath(path, ap)
                y += rowH + gap
            }

            // 底部说明卡（地方够才画）
            if (cardTop > y + 6f * density) {
                val card = RectF(left, cardTop, w - left, h - 40f * density)
                UiTheme.fillRound(
                    canvas, card.left, card.top, card.right, card.bottom, 16f * density, UiTheme.CARD
                )
                UiTheme.strokeRound(
                    canvas, card.left + 1f, card.top + 1f, card.right - 1f, card.bottom - 1f,
                    16f * density, UiTheme.STROKE, 1f * density
                )
                UiTheme.text(
                    canvas, "让功能变为免费", card.left + 16f * density, card.top + 28f * density,
                    13f * density, UiTheme.TEXT, true
                )
                UiTheme.text(
                    canvas, "这一版所有入口都还是占位，", card.left + 16f * density,
                    card.top + 48f * density, 11f * density, UiTheme.SUB, false
                )
                UiTheme.text(
                    canvas, "点开后会陆续接上真功能。", card.left + 16f * density,
                    card.top + 66f * density, 11f * density, UiTheme.SUB, false
                )
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRow = hit(event.x, event.y)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val idx = hit(event.x, event.y)
                    if (idx >= 0 && idx == downRow) onRowTap?.invoke()
                    downRow = -1
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    downRow = -1
                    invalidate()
                    return true
                }
            }
            return true
        }

        private fun hit(x: Float, y: Float): Int {
            rows.forEachIndexed { i, r -> if (r.contains(x, y)) return i }
            return -1
        }
    }
}
