package com.smarttoolbox.app.ui

import android.graphics.Bitmap

/**
 * 毛玻璃用的模糊：把截下来的底图缩到很小，再做两遍方框模糊，够快也不依赖任何第三方库。
 * （不用 RenderEffect 是因为它在软件画布上不可用，老系统也没有。）
 */
object BlurKit {

    /** 缩小 + 模糊，返回小图，画的时候放大铺到底部栏上 */
    fun blur(src: Bitmap, scale: Float, radius: Int): Bitmap {
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        boxBlur(small, radius)
        boxBlur(small, radius)
        return small
    }

    private fun boxBlur(bmp: Bitmap, r: Int) {
        if (r <= 0) return
        val w = bmp.width
        val h = bmp.height
        val buf = IntArray(w * h)
        bmp.getPixels(buf, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)

        // 横向
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var ar = 0
                var ag = 0
                var ab = 0
                var n = 0
                for (k in -r..r) {
                    val xx = x + k
                    if (xx < 0 || xx >= w) continue
                    val c = buf[row + xx]
                    ar += (c shr 16) and 0xFF
                    ag += (c shr 8) and 0xFF
                    ab += c and 0xFF
                    n++
                }
                out[row + x] = (0xFF shl 24) or ((ar / n) shl 16) or ((ag / n) shl 8) or (ab / n)
            }
        }

        // 纵向
        for (x in 0 until w) {
            for (y in 0 until h) {
                var ar = 0
                var ag = 0
                var ab = 0
                var n = 0
                for (k in -r..r) {
                    val yy = y + k
                    if (yy < 0 || yy >= h) continue
                    val c = out[yy * w + x]
                    ar += (c shr 16) and 0xFF
                    ag += (c shr 8) and 0xFF
                    ab += c and 0xFF
                    n++
                }
                buf[y * w + x] = (0xFF shl 24) or ((ar / n) shl 16) or ((ag / n) shl 8) or (ab / n)
            }
        }
        bmp.setPixels(buf, 0, w, 0, 0, w, h)
    }
}
