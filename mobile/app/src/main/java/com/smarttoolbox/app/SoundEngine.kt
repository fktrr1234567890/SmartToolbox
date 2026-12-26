package com.smarttoolbox.app

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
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
 * 「音为有你」引擎：音频修复 / 转格式（MP3） / 修复错误格式 / 修复编码 / 提取音频 / 器乐分离 / 剪辑。
 *
 * 转 MP3 走内置的 LAME（native），其余用安卓自带的编解码器（Media3 Transformer）。
 * 全部本地跑，不联网、不消耗额度。器乐分离是一段 PCM 处理：左右声道相减，中间的人声就没了。
 */
object SoundEngine {

    const val REPAIR = "repair"
    const val MP3 = "mp3"
    const val TRANSCODE = "transcode"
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

    /** 直接搬音轨（不解码、不重编）：又快又无损，编码被删掉一部分的文件也常能救回来 */
    private fun remux(src: File, dst: File, startMs: Long, endMs: Long, log: (String) -> Unit): String? {
        var ex: MediaExtractor? = null
        var mx: MediaMuxer? = null
        try {
            ex = MediaExtractor()
            ex.setDataSource(src.absolutePath)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val m = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("audio/")) {
                    idx = i
                    fmt = f
                    break
                }
            }
            if (idx < 0 || fmt == null) return "里面找不到音轨"
            val declaredUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            ex.selectTrack(idx)
            if (startMs > 0) ex.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            if (dst.exists()) dst.delete()
            mx = MediaMuxer(dst.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrack = mx.addTrack(fmt)
            mx.start()
            val buf = java.nio.ByteBuffer.allocateDirect(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var lastUs = 0L
            var bytes = 0L
            while (true) {
                val ts = ex.sampleTime
                if (ts < 0) break
                if (endMs > 0 && ts > endMs * 1000L) break
                buf.clear()
                val size = ex.readSampleData(buf, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = ts
                info.flags = ex.sampleFlags
                mx.writeSampleData(outTrack, buf, info)
                lastUs = ts
                bytes += size
                ex.advance()
            }
            mx.stop()
            mx.release()
            mx = null
            if (bytes <= 0) return "音轨里没有数据"
            val wantUs = if (endMs > 0) endMs * 1000L else declaredUs
            if (wantUs > 0 && lastUs < wantUs * 88 / 100) {
                return "只读到 " + (lastUs / 1000000) + " 秒 / 共 " + (wantUs / 1000000) + " 秒，后面的数据是缺的"
            }
            log("直接搬音轨完成：" + (lastUs / 1000000) + " 秒，没有重新编码")
            return null
        } catch (e: Exception) {
            return e.message ?: e.javaClass.simpleName
        } finally {
            runCatching { mx?.release() }
            runCatching { ex?.release() }
        }
    }

    private fun friendly(msg: String): String {
        val m = msg.lowercase()
        return when {
            m.contains("truncat") || m.contains("unexpected end") || m.contains("parser") ||
                m.contains("end of stream") -> "这个文件的音频数据不完整（像是被截断 / 删掉了一部分编码），系统解不出来。原话：" + msg
            m.contains("decoder") || m.contains("decode") || m.contains("codec") ->
                "系统里没有能解这个格式的编码器。原话：" + msg
            else -> msg
        }
    }

    fun run(
        ctx: Context,
        kind: String,
        src: File,
        dst: File,
        startSec: Int,
        endSec: Int,
        bitrate: Int = 192,
        preferRemux: Boolean = true,
        log: (String) -> Unit,
        done: (Boolean, String) -> Unit
    ) {
        // 转格式走真 MP3（LAME native）；其余走系统编解码器
        if (kind == MP3) {
            Mp3Encoder.encode(ctx, src, dst, bitrate, log, done)
            return
        }
        // 修复类 / 提取音频：先试着原地搬音轨，不行再重新编码（坏文件就有救了）
        val canRemux = kind == REPAIR || kind == FIXFMT || kind == EXTRACT
        if (preferRemux && canRemux) {
            val why = remux(src, dst, startSec * 1000L, endSec * 1000L, log)
            if (why == null) {
                done(true, "")
                return
            }
            log("直接搬不行（" + why + "），改用系统编码器重新编…")
            runCatching { if (dst.exists()) dst.delete() }
        }
        val processors: List<AudioProcessor> =
            if (kind == SEPARATE) listOf(VocalRemover()) else emptyList()
        val media = MediaItem.Builder().setUri(Uri.fromFile(src))
        if (kind == CLIP && endSec > startSec) {
            media.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startSec * 1000L)
                    .setEndPositionMs(endSec * 1000L)
                    .build()
            )
        }
        val item = EditedMediaItem.Builder(media.build())
            .setRemoveVideo(true)
            .setEffects(Effects(processors, emptyList()))
            .build()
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
                    done(false, friendly((exception.message ?: "转码失败") + cause))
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
