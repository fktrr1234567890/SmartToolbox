package com.smarttoolbox.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

/**
 * 底部毛玻璃栏：把身后的内容截一张小图、模糊掉，再铺一层白色半透明和高光，就是毛玻璃。
 * 里面放四个板块的按钮（首页 / 工具 / 记录 / 我的），只有第一个板块带抽屉入口。
 */
class FrostedBar(context: Context) : View(context) {

    /** 板块 */
    class Tab(val label: String, val icon: Int)

    companion object {
        const val ICON_HOME = 0
        const val ICON_TOOLS = 1
        const val ICON_HISTORY = 2
        const val ICON_MINE = 3
    }

    var tabs: List<Tab> = listOf(
        Tab("首页", ICON_HOME),
        Tab("工具", ICON_TOOLS),
        Tab("记录", ICON_HISTORY),
        Tab("我的", ICON_MINE)
    )

    var selected = 0
        set(value) {
            field = value
            invalidate()
        }

    /** 点某个板块 */
    var onSelect: ((Int) -> Unit)? = null

    /** 身后那块内容，用来截图做毛玻璃 */
    var contentSource: (() -> View?)? = null

    private val density = context.resources.displayMetrics.density
    private var blurred: Bitmap? = null
    private var contentH = 1
    private var downIndex = -1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    init {
        setWillNotDraw(false)
    }

    fun barHeight(): Float = UiTheme.dp(context, UiTheme.BAR_H)

    /** 内容变了（切板块、滚动）就调一下，下次画的时候重新截 */
    fun refreshBackdrop() {
        blurred = null
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            barHeight().toInt()
        )
    }

    private fun buildBackdrop() {
        val v = contentSource?.invoke() ?: return
        if (v.width <= 0 || v.height <= 0) return
        contentH = v.height.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        v.draw(c)
        blurred = BlurKit.blur(bmp, 0.14f, 3)
        bmp.recycle()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = UiTheme.dp(context, UiTheme.BAR_RADIUS)

        // 先把后面那块内容模糊着画进来
        if (blurred == null) buildBackdrop()
        val back = blurred
        if (back != null) {
            // 只取内容最底下「栏这么高」的那一条，等比放大铺满
            val k = back.height.toFloat() / contentH.toFloat()
            val stripH = (h * k).toInt().coerceAtLeast(1)
            val srcTop = (back.height - stripH).coerceIn(0, back.height - 1)
            val src = Rect(0, srcTop, back.width, back.height)
            val dst = RectF(0f, 0f, w, h)
            canvas.save()
            canvas.clipPath(UiTheme.roundPath(0f, 0f, w, h, radius))
            paint.reset()
            paint.isAntiAlias = true
            paint.isFilterBitmap = true
            canvas.drawBitmap(back, src, dst, paint)
            canvas.restore()
        }

        // 白色半透明 + 上深下浅，做出玻璃的厚度
        canvas.save()
        canvas.clipPath(UiTheme.roundPath(0f, 0f, w, h, radius))
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(UiTheme.GLASS, UiTheme.GLASS_2),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        canvas.restore()

        // 上沿高光 + 描边
        UiTheme.strokeRound(canvas, 0.5f, 0.5f, w - 0.5f, h, radius, UiTheme.GLASS_LINE, 1f * density)
        UiTheme.line(canvas, radius, 0.8f, w - radius, 0.8f, 0x66FFFFFF.toInt(), 1f * density)

        // 四个板块
        val n = tabs.size
        val slot = w / n
        for (i in 0 until n) {
            val cx = slot * i + slot / 2f
            val isSel = i == selected
            if (isSel) {
                val pw = 68f * density
                val ph = 46f * density
                UiTheme.fillRound(
                    canvas, cx - pw / 2f, 10f * density, cx + pw / 2f, 10f * density + ph,
                    ph / 2f, UiTheme.ACCENT_SOFT
                )
            }
            val color = if (isSel) UiTheme.TEXT else UiTheme.SUB
            drawIcon(canvas, tabs[i].icon, cx, 10f * density + 23f * density, color, isSel)
            UiTheme.text(
                canvas, tabs[i].label, cx, h - 12f * density,
                11f * density, color, isSel, 1
            )
        }
    }

    private fun drawIcon(c: Canvas, icon: Int, cx: Float, cy: Float, color: Int, selected: Boolean) {
        val s = 8.5f * density
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = (if (selected) 2.1f else 1.8f) * density
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.color = color

        when (icon) {
            ICON_HOME -> {
                // 屋顶 + 身子
                val path = Path()
                path.moveTo(cx - s, cy - s * 0.1f)
                path.lineTo(cx, cy - s)
                path.lineTo(cx + s, cy - s * 0.1f)
                c.drawPath(path, p)
                val r = RectF(cx - s * 0.62f, cy - s * 0.05f, cx + s * 0.62f, cy + s)
                c.drawRoundRect(r, 2f * density, 2f * density, p)
            }
            ICON_TOOLS -> {
                // 四个小格子（跟电脑端一致，不要扳手，容易看成放大镜）
                val off = s * 0.42f
                val half = s * 0.32f
                for (ox in intArrayOf(-1, 1)) {
                    for (oy in intArrayOf(-1, 1)) {
                        val mx = cx + ox * off
                        val my = cy + oy * off
                        c.drawRoundRect(
                            RectF(mx - half, my - half, mx + half, my + half),
                            2f * density, 2f * density, p
                        )
                    }
                }
            }
            ICON_HISTORY -> {
                c.drawCircle(cx, cy, s * 0.85f, p)
                c.drawLine(cx, cy, cx, cy - s * 0.45f, p)
                c.drawLine(cx, cy, cx + s * 0.42f, cy + s * 0.16f, p)
            }
            ICON_MINE -> {
                c.drawCircle(cx, cy - s * 0.35f, s * 0.38f, p)
                val path = Path()
                path.addArc(
                    RectF(cx - s * 0.72f, cy + s * 0.05f, cx + s * 0.72f, cy + s * 1.5f),
                    200f, 140f
                )
                c.drawPath(path, p)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val slot = width.toFloat() / tabs.size
        val idx = (event.x / slot).toInt().coerceIn(0, tabs.size - 1)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downIndex = idx
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (downIndex == idx && event.y <= height) {
                    if (selected != idx) selected = idx
                    onSelect?.invoke(idx)
                }
                downIndex = -1
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                downIndex = -1
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
