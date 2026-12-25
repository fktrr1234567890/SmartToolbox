package com.smarttoolbox.app

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.transformer.ClippingConfiguration
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 「音为有你」引擎：音频修复 / 转格式 / 修复错误格式 / 修复编码 / 提取音频 / 器乐分离 / 剪辑。
 *
 * 全部用安卓自带的编解码器（Media3 Transformer）在手机本地跑：不联网、不装二进制、不消耗额度。
 * 器乐分离是一段 PCM 处理：左右声道相减，中间的人声就没了，剩伴奏。
 */
object SoundEngine {

    const val REPAIR = "repair"
    const val MP3 = "mp3"
    const val FIXFMT = "fixfmt"
    const val FIXENC = "fixenc"
    const val EXTRACT = "extract"
    const val SEPARATE = "separate"
    const val CLIP = "clip"

    /** 抽伴奏：左 = 左-右，右 = 右-左（中间的人声相互抵消） */
    private class VocalRemover : BaseAudioProcessor() {
        override fun onConfigure(
            inputAudioFormat: AudioProcessor.AudioFormat
        ): AudioProcessor.AudioFormat = inputAudioFormat

        override fun queueInput(inputBuffer: ByteBuffer) {
            val size = inputBuffer.remaining()
            val out = replaceOutputBuffer(size)
            val src = inputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val dst = out.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            while (src.remaining() >= 2 && dst.remaining() >= 2) {
                val l = src.get().toInt()
                val r = src.get().toInt()
                dst.put((l - r).toShort())
                dst.put((r - l).toShort())
            }
            out.flip()
        }
    }

    fun run(
        ctx: Context,
        kind: String,
        src: File,
        dst: File,
        startSec: Int,
        endSec: Int,
        log: (String) -> Unit,
        done: (Boolean, String) -> Unit
    ) {
        val processors: List<AudioProcessor> =
            if (kind == SEPARATE) listOf(VocalRemover()) else emptyList()
        val builder = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(src)))
            .setRemoveVideo(true)
            .setEffects(Effects(processors, emptyList()))
        if (kind == CLIP && endSec > startSec) {
            builder.setClippingConfiguration(
                ClippingConfiguration.Builder()
                    .setStartPositionMs(startSec * 1000L)
                    .setEndPositionMs(endSec * 1000L)
                    .build()
            )
        }
        val item = builder.build()
        val transformer = Transformer.Builder(ctx)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done(true, "")
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException
                ) {
                    val cause = exception.cause?.let { " ← " + (it.message ?: it.javaClass.simpleName) } ?: ""
                    done(false, (exception.message ?: "转码失败") + cause)
                }
            })
            .build()
        try {
            if (dst.exists()) dst.delete()
            transformer.start(item, dst.absolutePath)
            log("已交给系统编解码器处理…")
        } catch (e: Exception) {
            done(false, e.message ?: e.toString())
        }
    }
}
