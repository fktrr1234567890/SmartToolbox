package com.smarttoolbox.app

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File

/**
 * 手机端真正的 MP3 编码：系统没有 MP3 编码器，所以把开源 LAME 编进 apk（native）。
 * 流程：MediaExtractor 取音轨 → MediaCodec 解成 PCM → LAME 编成 MP3。
 * 全程本地跑，不联网、不消耗额度。码率由调用方传（128 / 192 / 320）。
 */
object Mp3Encoder {

    init {
        System.loadLibrary("mp3jni")
    }

    private external fun nInit(sr: Int, ch: Int, kbps: Int): Long
    private external fun nEncode(h: Long, pcm: ByteArray, len: Int, out: ByteArray): Int
    private external fun nFlush(h: Long, out: ByteArray): Int
    private external fun nClose(h: Long)

    fun encode(
        ctx: Context,
        src: File,
        dst: File,
        kbps: Int = 192,
        log: (String) -> Unit,
        done: (Boolean, String) -> Unit
    ) {
        var ex: MediaExtractor? = null
        var codec: MediaCodec? = null
        var h = 0L
        var out: java.io.FileOutputStream? = null
        try {
            ex = MediaExtractor()
            ex.setDataSource(src.absolutePath)
            var track = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val m = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("audio/")) {
                    track = i
                    fmt = f
                    break
                }
            }
            if (track < 0 || fmt == null) {
                done(false, "这个文件里没有音轨")
                return
            }
            ex.selectTrack(track)
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            val sr = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            if (ch != 1 && ch != 2) {
                done(false, "暂只支持单 / 双声道，这个文件是 " + ch + " 声道")
                return
            }
            log("音轨：" + mime + " " + sr + "Hz " + ch + "声道，编成 " + kbps + "k MP3")
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(fmt, null, null, 0)
            codec.start()

            h = nInit(sr, ch, kbps)
            if (h == 0L) {
                done(false, "LAME 初始化失败（采样率 " + sr + " 不被支持）")
                return
            }
            out = java.io.FileOutputStream(dst)

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var total = 0L
            while (!outputDone) {
                if (!inputDone) {
                    val idx = codec.dequeueInputBuffer(10000)
                    if (idx >= 0) {
                        val buf = codec.getInputBuffer(idx)!!
                        val size = ex.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(idx, 0, size, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10000)
                if (oi >= 0) {
                    if (info.size > 0) {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset)
                        ob.limit(info.offset + info.size)
                        val pcm = ByteArray(info.size)
                        ob.get(pcm)
                        val cap = pcm.size / 2 + 7200
                        val mb = ByteArray(cap)
                        val n = nEncode(h, pcm, pcm.size, mb)
                        if (n > 0) {
                            out.write(mb, 0, n)
                            total += n
                        }
                    }
                    codec.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    log("解码器输出格式：" + codec.outputFormat)
                }
            }
            val tail = ByteArray(7200)
            val n = nFlush(h, tail)
            if (n > 0) {
                out.write(tail, 0, n)
                total += n
            }
            out.flush()
            log("写出 " + total + " 字节")
            done(true, "")
        } catch (e: Exception) {
            done(false, (e.message ?: e.toString()))
        } finally {
            try {
                out?.close()
            } catch (e: Exception) {
            }
            if (h != 0L) {
                try {
                    nClose(h)
                } catch (e: Exception) {
                }
            }
            try {
                codec?.stop()
                codec?.release()
            } catch (e: Exception) {
            }
            try {
                ex?.release()
            } catch (e: Exception) {
            }
        }
    }
}
