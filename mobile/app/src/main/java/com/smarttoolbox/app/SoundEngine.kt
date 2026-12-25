package com.smarttoolbox.app

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode

/**
 * 「音为有你」的引擎：七个功能各一条 ffmpeg 命令，全部在手机本地跑，不联网。
 */
object SoundEngine {

    const val REPAIR = "repair"
    const val MP3 = "mp3"
    const val FIXFMT = "fixfmt"
    const val FIXENC = "fixenc"
    const val EXTRACT = "extract"
    const val SEPARATE = "separate"
    const val CLIP = "clip"

    private fun q(p: String) = "'" + p.replace("'", "'\\''") + "'"

    fun cmd(kind: String, input: String, output: String, start: Int, end: Int): String {
        val i = q(input)
        val o = q(output)
        return when (kind) {
            REPAIR -> "-y -i $i -c copy -movflags +faststart $o"
            MP3 -> "-y -i $i -vn -c:a libmp3lame -q:a 2 $o"
            FIXFMT -> "-y -i $i -c copy $o"
            FIXENC -> "-y -i $i -ar 48000 -ac 2 -c:a aac -b:a 192k $o"
            EXTRACT -> "-y -i $i -vn -c:a aac -b:a 192k $o"
            SEPARATE -> "-y -i $i -af pan=stereo|c0=c0-c1|c1=c1-c0 -c:a aac -b:a 192k $o"
            CLIP -> {
                val e = if (end > start) "-to $end" else ""
                "-y -ss $start $e -i $i -c copy $o"
            }
            else -> "-y -i $i $o"
        }
    }

    fun ext(kind: String): String = when (kind) {
        MP3 -> "mp3"
        else -> "m4a"
    }

    /** 问 ffprobe 这文件真实是什么格式，返回合适扩展名（修错误格式用） */
    fun probeExt(input: String, done: (String) -> Unit) {
        try {
            val info = FFprobeKit.getMediaInformation(input).mediaInformation
            val fmt = (info?.format ?: "").lowercase()
            val ext = when {
                fmt.contains("mp3") -> "mp3"
                fmt.contains("wav") -> "wav"
                fmt.contains("flac") -> "flac"
                fmt.contains("ogg") || fmt.contains("vorbis") -> "ogg"
                else -> "m4a"
            }
            done(ext)
        } catch (e: Exception) {
            done("m4a")
        }
    }

    fun run(command: String, onLog: (String) -> Unit, done: (Boolean, String) -> Unit) {
        FFmpegKit.executeAsync(command, { session ->
            done(ReturnCode.isSuccess(session.returnCode), session.output ?: "")
        }, { line ->
            onLog(line.message ?: "")
        }, null)
    }
}
