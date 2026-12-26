package com.smarttoolbox.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.smarttoolbox.app.ui.UiTheme
import java.io.File

/**
 * 「音为有你」：应用内完整功能，不再跳仓库。
 * 每个按钮点了先弹参数弹窗，选完、确认了才跑，不会一按就开跑。
 */
class SoundActivity : Activity() {

    companion object {
        const val REQ_AUDIO = 501
        const val REQ_VIDEO = 502
    }

    private val main = Handler(Looper.getMainLooper())
    private lateinit var outDir: File
    private lateinit var logView: TextView
    private lateinit var startIn: EditText
    private lateinit var endIn: EditText
    private var busy = false
    private var pending = ""
    private var mp3 = true
    private var kbps = 192
    private var remux = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        outDir = File(getExternalFilesDir(null), "音为有你").also { it.mkdirs() }

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setBackgroundColor(UiTheme.BG)
        col.setPadding(d(18), d(10), d(18), d(30))

        val back = txt("← 返回", 13f, UiTheme.SUB)
        back.setPadding(0, d(8), 0, d(8))
        back.setOnClickListener { finish() }
        col.addView(back)
        col.addView(txt("音为有你", 24f, UiTheme.TEXT, true))
        val tip = txt("音频修复 · 转格式 · 修复错误格式 · 修复编码 · 提取音频 · 器乐分离 · 剪辑", 11f, UiTheme.SUB)
        tip.setPadding(0, d(4), 0, d(4))
        col.addView(tip)
        val tip2 = txt("全部在手机本地跑（系统编解码器 + 内置 LAME），不联网、不消耗额度", 11f, UiTheme.MUTED)
        tip2.setPadding(0, d(2), 0, d(12))
        col.addView(tip2)

        val row0 = LinearLayout(this)
        row0.orientation = LinearLayout.HORIZONTAL
        startIn = num("起点（秒）")
        endIn = num("终点（秒）")
        row0.addView(startIn, w(1f))
        row0.addView(endIn, w(1f))
        col.addView(row0)

        addBtn(col, "音频修复", SoundEngine.REPAIR, false)
        addBtn(col, "转格式（MP3 / M4A）", SoundEngine.MP3, false)
        addBtn(col, "修复错误格式", SoundEngine.FIXFMT, false)
        addBtn(col, "修复编码", SoundEngine.FIXENC, false)
        addBtn(col, "提取音频（从视频）", SoundEngine.EXTRACT, true)
        addBtn(col, "器乐分离（抽伴奏）", SoundEngine.SEPARATE, false)
        addBtn(col, "剪辑（按起止秒）", SoundEngine.CLIP, false)

        logView = txt("输出目录：" + outDir.absolutePath, 10.5f, UiTheme.SUB)
        logView.setPadding(d(10), d(10), d(10), d(10))
        boxed(logView, UiTheme.CARD)
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.topMargin = d(12)
        col.addView(logView, lp)

        val sv = ScrollView(this)
        sv.addView(col)
        val root = FrameLayout(this)
        root.setBackgroundColor(UiTheme.BG)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun d(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun w(weight: Float) = LinearLayout.LayoutParams(0, d(44), weight).also { it.rightMargin = d(8) }

    private fun boxed(v: View, bg: Int) {
        val g = GradientDrawable()
        g.cornerRadius = d(12).toFloat()
        g.setColor(bg)
        g.setStroke(d(1), UiTheme.STROKE)
        v.background = g
    }

    private fun txt(s: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.setTextSize(sp)
        t.setTextColor(color)
        t.setTypeface(if (bold) UiTheme.bold() else UiTheme.normal())
        return t
    }

    private fun num(hint: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setTextSize(12f)
        e.setTextColor(UiTheme.TEXT)
        e.setHintTextColor(UiTheme.MUTED)
        e.setSingleLine(true)
        e.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        boxed(e, UiTheme.CARD_2)
        return e
    }

    private fun addBtn(col: LinearLayout, label: String, kind: String, video: Boolean) {
        val t = txt(label, 13f, UiTheme.TEXT, true)
        t.gravity = Gravity.CENTER_VERTICAL
        t.setPadding(d(14), 0, d(14), 0)
        boxed(t, UiTheme.CARD)
        t.setOnClickListener { askOptions(kind, video) }
        val lp = LinearLayout.LayoutParams(-1, d(46))
        lp.bottomMargin = d(8)
        col.addView(t, lp)
    }

    /** 每个按钮点了先问清楚要什么参数，绝不直接开跑 */
    private fun askOptions(kind: String, video: Boolean) {
        if (busy) {
            toast("上一个还在跑，等它完")
            return
        }
        when (kind) {
            SoundEngine.MP3 -> {
                val items = arrayOf(
                    "MP3 · 320k（音质最高，文件最大）",
                    "MP3 · 192k（推荐）",
                    "MP3 · 128k（省空间）",
                    "M4A · 系统 AAC（兼容性最好）"
                )
                AlertDialog.Builder(this)
                    .setTitle("转格式：先选输出")
                    .setItems(items) { _, i ->
                        when (i) {
                            0 -> { mp3 = true; kbps = 320 }
                            1 -> { mp3 = true; kbps = 192 }
                            2 -> { mp3 = true; kbps = 128 }
                            else -> mp3 = false
                        }
                        pending = if (mp3) SoundEngine.MP3 else SoundEngine.TRANSCODE
                        pickFile(video)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
            SoundEngine.CLIP -> {
                AlertDialog.Builder(this)
                    .setTitle("剪辑：确认范围")
                    .setMessage("按上面填的起点 / 终点（秒）来剪，剪完输出 M4A。\n" +
                        "起点 " + (startIn.text.toString().trim().ifBlank { "0" }) +
                        " 秒，终点 " + (endIn.text.toString().trim().ifBlank { "没填" }) + " 秒。")
                    .setPositiveButton("选文件并开剪") { _, _ ->
                        pending = kind
                        pickFile(video)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
            SoundEngine.REPAIR, SoundEngine.FIXFMT, SoundEngine.EXTRACT -> {
                AlertDialog.Builder(this)
                    .setTitle(label(kind))
                    .setMessage(describe(kind))
                    .setPositiveButton("直接搬音轨（快、无损）") { _, _ ->
                        remux = true
                        pending = kind
                        pickFile(video)
                    }
                    .setNeutralButton("强制重新编码") { _, _ ->
                        remux = false
                        pending = kind
                        pickFile(video)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
            SoundEngine.FIXENC -> {
                AlertDialog.Builder(this)
                    .setTitle(label(kind))
                    .setMessage("重新编成标准 AAC（M4A），设备放不出来的问题基本都能解决。\n" +
                        "坏得很彻底的文件会先试一遍不重编的搬音轨。")
                    .setPositiveButton("开始（先试着搬音轨）") { _, _ ->
                        remux = true
                        pending = kind
                        pickFile(video)
                    }
                    .setNeutralButton("只重新编码") { _, _ ->
                        remux = false
                        pending = kind
                        pickFile(video)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
            else -> {
                AlertDialog.Builder(this)
                    .setTitle(label(kind))
                    .setMessage(describe(kind))
                    .setPositiveButton("选文件开始") { _, _ ->
                        pending = kind
                        pickFile(video)
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }
    }

    private fun describe(kind: String): String = when (kind) {
        SoundEngine.REPAIR -> "把文件重新封装成标准 M4A，音质不动、速度快；封装坏了也能救。"
        SoundEngine.FIXFMT -> "不管后缀写的是什么，按真实内容重新识别成标准格式。"
        SoundEngine.EXTRACT -> "只留音轨，把视频画面扔掉，输出 M4A。"
        SoundEngine.SEPARATE -> "左右声道相减抽伴奏：人声会被削掉，输出 M4A。\n建议本来就左右分离的立体声文件用。"
        else -> "选一个文件就开始。"
    }

    private fun pickFile(video: Boolean) {
        val i = Intent(Intent.ACTION_GET_CONTENT)
        i.type = if (video) "video/*" else "audio/*"
        i.addCategory(Intent.CATEGORY_OPENABLE)
        startActivityForResult(i, if (video) REQ_VIDEO else REQ_AUDIO)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        val name = displayName(uri)
        log("选中：" + name)
        val tmp = File(cacheDir, "in_" + System.currentTimeMillis() + "_" + name)
        try {
            contentResolver.openInputStream(uri).use { ins ->
                tmp.outputStream().use { out -> ins!!.copyTo(out) }
            }
        } catch (e: Exception) {
            log("读文件失败：" + (e.message ?: ""))
            return
        }
        run(pending, tmp, name.substringBeforeLast("."))
    }

    private fun displayName(uri: Uri): String {
        try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "音频"
            }
        } catch (e: Exception) {
        }
        return uri.lastPathSegment ?: "音频"
    }

    private fun run(kind: String, input: File, base: String) {
        val start = startIn.text.toString().trim().toIntOrNull() ?: 0
        val end = endIn.text.toString().trim().toIntOrNull() ?: 0
        if (kind == SoundEngine.CLIP && end <= start) {
            toast("剪辑先填起点 / 终点（秒），终点要比起点大")
            return
        }
        busy = true
        log("开始：" + label(kind) + " …")
        val ext = if (kind == SoundEngine.MP3) "mp3" else "m4a"
        val outFile = File(outDir, base + "_" + label(kind) + "." + ext)
        SoundEngine.run(this, kind, input, outFile, start, end, kbps, remux, { line ->
            if (line.isNotBlank()) main.post { log(line.trim().take(160)) }
        }, { ok, err ->
            main.post {
                busy = false
                if (ok) {
                    val size = if (outFile.exists()) outFile.length() else 0L
                    log("完成 ✓ " + outFile.name + "（" + human(size) + "）\n存到：" + outFile.absolutePath)
                    toast("好了：" + outFile.name)
                } else {
                    log("失败 ✗ " + err.take(200))
                }
            }
        })
    }

    private fun label(kind: String) = when (kind) {
        SoundEngine.REPAIR -> "音频修复"
        SoundEngine.MP3 -> "转格式"
        SoundEngine.FIXFMT -> "修复错误格式"
        SoundEngine.TRANSCODE -> "转格式"
        SoundEngine.FIXENC -> "修复编码"
        SoundEngine.EXTRACT -> "提取音频"
        SoundEngine.SEPARATE -> "器乐分离"
        else -> "剪辑"
    }

    private fun human(n: Long): String {
        if (n <= 0) return "0B"
        val u = arrayOf("B", "KB", "MB", "GB")
        var v = n.toDouble()
        var i = 0
        while (v >= 1024 && i < u.size - 1) {
            v /= 1024
            i++
        }
        return if (i == 0) String.format("%.0f%s", v, u[i]) else String.format("%.1f%s", v, u[i])
    }

    private fun log(s: String) {
        val lines = logView.text.toString().lines().takeLast(14).toMutableList()
        lines.add(s)
        logView.text = lines.joinToString("\n")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
