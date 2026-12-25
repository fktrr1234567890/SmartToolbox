package com.smarttoolbox.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/**
 * 全应用一套颜色和画法：四个板块、底部毛玻璃栅、抽屉、占位按钮、真功能卡片都从这里取，
 * 改颜色只需要改这一个文件，跟电脑端 pc/ui/theme.py 里的值一一对应。
 */
object UiTheme {

    // ---------- 颜色（跟电脑端一致） ----------
    const val BG = 0xFF0E1422.toInt()          // 页面深蓝底
    const val BG_DEEP = 0xFF0A0F1A.toInt()     // 更深的底（抽屉、渐变末端）
    const val CARD = 0xFF16202F.toInt()        // 卡片
    const val CARD_2 = 0xFF1B2536.toInt()      // 次级卡片
    const val STROKE = 0xFF24304A.toInt()      // 描边
    const val TEXT = 0xFFE9EDF4.toInt()        // 主文字
    const val SUB = 0xFF93A0B4.toInt()         // 次要文字
    const val MUTED = 0xFF6B7A90.toInt()       // 更淡的说明字（跟电脑端一样）
    const val ACCENT = 0xFFC8332B.toInt()      // 主题红
    const val ACCENT_SOFT = 0x26C8332B.toInt() // 主题红的淡底（选中态）
    const val WARN = 0xFFE0453A.toInt()        // 未完成
    const val GLASS = 0x1EFFFFFF.toInt()       // 毛玻璃叠加的白色
    const val GLASS_2 = 0x08FFFFFF.toInt()
    const val GLASS_LINE = 0x33FFFFFF.toInt()  // 毛玻璃上沿高光

    // ---------- 尺寸（dp） ----------
    const val BAR_H = 78f        // 底部栅高
    const val BAR_RADIUS = 26f   // 底部栅上圆角
    const val PAGE_PAD = 20f
    const val BTN_H = 92f        // 占位按钮高
    const val BTN_RADIUS = 18f
    const val BTN_GAP = 12f

    fun dp(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    fun bold(): Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    fun normal(): Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

    // ---------- 画法 ----------
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    /** 圆角矩形（只填色） */
    fun fillRound(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.FILL
        p.color = color
        c.drawRoundRect(RectF(l, t, r, b), radius, radius, p)
    }

    /** 圆角矩形（描边） */
    fun strokeRound(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int, w: Float) {
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.STROKE
        p.strokeWidth = w
        p.color = color
        c.drawRoundRect(RectF(l, t, r, b), radius, radius, p)
    }

    /** 只要上面两个角是圆的（底部栅用） */
    fun fillTopRound(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        val path = Path()
        path.addRoundRect(
            RectF(l, t, r, b), floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
            Path.Direction.CW
        )
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.FILL
        p.color = color
        c.drawPath(path, p)
    }

    /** 四角都圆的路（浮起来的栅用这个，跟电脑端一致） */
    fun roundPath(l: Float, t: Float, r: Float, b: Float, radius: Float): Path {
        val path = Path()
        path.addRoundRect(RectF(l, t, r, b), radius, radius, Path.Direction.CW)
        return path
    }

    fun topRoundPath(l: Float, t: Float, r: Float, b: Float, radius: Float): Path {
        val path = Path()
        path.addRoundRect(
            RectF(l, t, r, b), floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
            Path.Direction.CW
        )
        return path
    }

    /** 文字；anchor: 0 左、1 中、2 右 */
    fun text(
        c: Canvas, s: String, x: Float, y: Float, sizePx: Float, color: Int,
        isBold: Boolean = false, anchor: Int = 0, letterSpacing: Float = 0f
    ) {
        p.reset()
        p.isAntiAlias = true
        p.color = color
        p.textSize = sizePx
        p.typeface = if (isBold) bold() else normal()
        p.letterSpacing = letterSpacing
        p.textAlign = when (anchor) {
            1 -> Paint.Align.CENTER
            2 -> Paint.Align.RIGHT
            else -> Paint.Align.LEFT
        }
        c.drawText(s, x, y, p)
    }

    fun textWidth(s: String, sizePx: Float, isBold: Boolean = false): Float {
        p.reset()
        p.isAntiAlias = true
        p.textSize = sizePx
        p.typeface = if (isBold) bold() else normal()
        return p.measureText(s)
    }

    /** 一条线 */
    fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.STROKE
        p.strokeWidth = w
        p.strokeCap = Paint.Cap.ROUND
        p.color = color
        c.drawLine(x1, y1, x2, y2, p)
    }

    /** 半透明遮罩 */
    fun scrim(c: Canvas, color: Int) {
        p.reset()
        p.color = color
        c.drawRect(0f, 0f, c.width.toFloat(), c.height.toFloat(), p)
    }
}
