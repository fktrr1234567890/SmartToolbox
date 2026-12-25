package com.smarttoolbox.app.net

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * 收到文件后「变成国内哪都能打开的格式」。
 *
 * 手机这边只带得动图片：webp / heic / bmp / tif / gif 统一转成 jpg。
 * 音频、视频手机没有转码引擎（也不能为了这个塞几十兆的 ffmpeg），
 * 所以电脑发过来之前就已经转成 mp3 / mp4 了（见电脑端 net/convert.py），
 * 这里遇到不认识的格式就原样留着，并把原因写回去，不让用户以为丢了。
 */
object Conv {

    /** 能被系统原生打开的图片，收到也不用动 */
    private val fine = setOf("jpg", "jpeg", "png")

    data class Result(val file: File, val note: String)

    fun extOf(name: String): String =
        name.substringAfterLast('.', "").lowercase()

    fun convert(ctx: Context, f: File): Result {
        val e = extOf(f.name)
        if (e in fine) return Result(f, "")

        if (e in setOf("webp", "heic", "heif", "bmp", "tif", "tiff", "gif", "avif")) {
            val bmp: Bitmap? = try {
                BitmapFactory.decodeFile(f.absolutePath)
            } catch (t: Throwable) {
                null
            }
            if (bmp != null) {
                val out = File(f.parentFile, f.nameWithoutExtension + ".jpg")
                val ok = try {
                    out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    true
                } catch (t: Throwable) {
                    false
                }
                if (ok && out.length() > 0) {
                    bmp.recycle()
                    return Result(out, "（已转成 jpg，原文件也留着）")
                }
            }
            return Result(f, "（这台手机解不开这个图，原样放着）")
        }

        return Result(f, "")
    }
}
