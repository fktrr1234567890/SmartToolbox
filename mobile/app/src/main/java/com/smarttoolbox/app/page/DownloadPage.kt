package com.smarttoolbox.app.page

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.smarttoolbox.app.ui.UiTheme
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * 「超级下载」手机版：检测 → 选一档（先看到预计占用） → 全速下。
 * 直链报真实大小、能不能多线程；网页把页里能直接下的视频列出来；
 * 打不开就把原始报错原样弹出来。
 */
class DownloadPage(private val act: Activity) : FrameLayout(act) {

    class Opt(val label: String, val url: String, val size: Long, val ranges: Boolean)
    class Probe(val title: String, val source: String, val opts: List<Opt>)
    class Job(val opt: Opt, val file: File) {
        @Volatile var dead = false
        val done = AtomicLong(0)
        val total = AtomicLong(if (opt.size > 0) opt.size else 0L)
        @Volatile var finished = false
    }

    private val main = Handler(Looper.getMainLooper())
    private val dir = File(act.getExternalFilesDir(null), "下载")
    private val urlIn = EditText(act)
    private val optBox = LinearLayout(act)
    private val sizeTxt = TextView(act)
    private val prog = ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal)
    private val statusTxt = TextView(act)
    private val errTxt = TextView(act)
    private val goBtn = TextView(act)
    private val cancelBtn = TextView(act)
    private var probe: Probe? = null
    private var sel = 0
    private var job: Job? = null

    init {
        setBackgroundColor(UiTheme.BG)
        dir.mkdirs()
        val col = LinearLayout(act)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(d(18), d(10), d(18), d(110))

        val back = txt("← 返回", 13f, UiTheme.SUB)
        back.setPadding(0, d(8), 0, d(8))
        back.setOnClickListener { hide() }
        col.addView(back)
        col.addView(txt("超级下载", 24f, UiTheme.TEXT, true))
        val tip = txt("给个链接，先看清能不能下、能下多大，再全速拉", 12f, UiTheme.SUB)
        tip.setPadding(0, d(4), 0, d(14))
        col.addView(tip)

        urlIn.hint = "粘贴视频页或文件直链"
        urlIn.setTextSize(13f)
        urlIn.setTextColor(UiTheme.TEXT)
        urlIn.setHintTextColor(UiTheme.MUTED)
        urlIn.setSingleLine(true)
        urlIn.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        boxed(urlIn, UiTheme.CARD_2)
        col.addView(urlIn, LinearLayout.LayoutParams(-1, d(48)))

        val row = LinearLayout(act)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, d(10), 0, 0)
        val paste = btn("粘贴", false, 12.5f)
        paste.setOnClickListener { pasteClip() }
        val clear = btn("清空", false, 12.5f)
        clear.setOnClickListener { clearAll() }
        val check = btn("检测", true, 12.5f)
        check.setOnClickListener { doProbe() }
        row.addView(paste, wp(1f))
        row.addView(clear, wp(1f))
        row.addView(check, wp(1.2f))
        col.addView(row)

        optBox.orientation = LinearLayout.VERTICAL
        optBox.setPadding(0, d(12), 0, 0)
        col.addView(optBox)

        sizeTxt.setTextSize(12f)
        sizeTxt.setTextColor(UiTheme.SUB)
        sizeTxt.setTypeface(UiTheme.bold())
        sizeTxt.setPadding(0, d(10), 0, d(8))
        col.addView(sizeTxt)

        val row2 = LinearLayout(act)
        row2.orientation = LinearLayout.HORIZONTAL
        goBtn.text = "开始下载"
        styleBtn(goBtn, true, 12.5f)
        goBtn.gravity = Gravity.CENTER
        goBtn.setOnClickListener { start() }
        cancelBtn.text = "取消"
        styleBtn(cancelBtn, false, 12.5f)
        cancelBtn.gravity = Gravity.CENTER
        cancelBtn.setOnClickListener {
            val j = job
            if (j != null) {
                j.dead = true
                statusTxt.text = "已取消"
            }
        }
        val open = btn("打开下载文件夹", false, 11f)
        open.setOnClickListener { openDir() }
        row2.addView(goBtn, wp(1f))
        row2.addView(cancelBtn, wp(0.9f))
        row2.addView(open, wp(1.4f))
        col.addView(row2)

        prog.max = 1000
        prog.progressTintList = android.content.res.ColorStateList.valueOf(UiTheme.ACCENT)
        prog.setPadding(0, d(12), 0, 0)
        col.addView(prog)

        statusTxt.setTextSize(11f)
        statusTxt.setTextColor(UiTheme.MUTED)
        statusTxt.setPadding(0, d(6), 0, 0)
        statusTxt.text = "下好的文件存到：" + dir.absolutePath
        col.addView(statusTxt)

        errTxt.setTextSize(11f)
        errTxt.setTextColor(UiTheme.WARN)
        errTxt.setPadding(d(10), d(8), d(10), d(8))
        errTxt.visibility = View.GONE
        boxed(errTxt, UiTheme.CARD)
        col.addView(errTxt)

        val sv = ScrollView(act)
        sv.addView(col)
        addView(sv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        renderOpts()
    }

    // ---------- 小工具 ----------
    private fun d(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun wp(w: Float): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(0, d(42), w)
        p.rightMargin = d(8)
        return p
    }

    private fun txt(s: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(act)
        t.text = s
        t.setTextSize(sp)
        t.setTextColor(color)
        t.setTypeface(if (bold) UiTheme.bold() else UiTheme.normal())
        return t
    }

    private fun boxed(v: View, bg: Int) {
        val g = GradientDrawable()
        g.cornerRadius = d(12).toFloat()
        g.setColor(bg)
        g.setStroke(d(1), UiTheme.STROKE)
        v.background = g
    }

    private fun styleBtn(t: TextView, accent: Boolean, sp: Float) {
        t.setTextSize(sp)
        t.setTextColor(if (accent) 0xFFFFFFFF.toInt() else UiTheme.TEXT)
        t.setTypeface(UiTheme.bold())
        val g = GradientDrawable()
        g.cornerRadius = d(12).toFloat()
        g.setColor(if (accent) UiTheme.ACCENT else UiTheme.CARD_2)
        if (!accent) g.setStroke(d(1), UiTheme.STROKE)
        t.background = g
    }

    private fun btn(s: String, accent: Boolean, sp: Float): TextView {
        val t = txt(s, sp, if (accent) 0xFFFFFFFF.toInt() else UiTheme.TEXT, true)
        t.gravity = Gravity.CENTER
        styleBtn(t, accent, sp)
        return t
    }

    private fun toast(s: String) = Toast.makeText(act, s, Toast.LENGTH_SHORT).show()

    private fun pasteClip() {
        val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val s = cm.primaryClip?.getItemAt(0)?.coerceToText(act)?.toString()?.trim().orEmpty()
        if (s.isEmpty()) {
            toast("剪贴板里没有文字")
            return
        }
        urlIn.setText(s.split("\n").first())
    }

    private fun clearAll() {
        urlIn.setText("")
        probe = null
        errTxt.visibility = View.GONE
        statusTxt.text = ""
        renderOpts()
    }

    private fun openDir() {
        try {
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(android.net.Uri.parse(dir.absolutePath), "resource/folder")
            act.startActivity(i)
        } catch (e: Exception) {
            toast("文件在：" + dir.absolutePath)
        }
    }

    fun show() {
        visibility = View.VISIBLE
        bringToFront()
    }

    fun hide() {
        visibility = View.GONE
    }

    private fun fail(text: String) {
        errTxt.text = text
        errTxt.visibility = View.VISIBLE
        try {
            AlertDialog.Builder(act)
                .setTitle("链接打不开")
                .setMessage("下面是原始报错，照着这条找 bug：\n\n" + text)
                .setPositiveButton("知道了", null)
                .show()
        } catch (e: Exception) {
        }
        statusTxt.text = "没下成：" + text.split("\n").first()
    }

    private fun renderOpts() {
        optBox.removeAllViews()
        val p = probe
        if (p == null) {
            sizeTxt.text = ""
            return
        }
        optBox.addView(txt(p.title.take(42), 14f, UiTheme.TEXT, true))
        val src = txt(p.source, 11f, UiTheme.SUB)
        src.setPadding(0, d(2), 0, d(8))
        optBox.addView(src)
        p.opts.forEachIndexed { i, o ->
            val on = i == sel
            val row = LinearLayout(act)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(d(12), d(10), d(12), d(10))
            val g = GradientDrawable()
            g.cornerRadius = d(10).toFloat()
            g.setColor(if (on) UiTheme.ACCENT_SOFT else UiTheme.CARD)
            g.setStroke(d(1), if (on) UiTheme.ACCENT else UiTheme.STROKE)
            row.background = g
            row.addView(txt(if (on) "● " else "○ ", 10f, if (on) UiTheme.ACCENT else UiTheme.SUB))
            row.addView(txt(o.label, 12f, if (on) UiTheme.TEXT else UiTheme.SUB, on))
            row.setOnClickListener {
                sel = i
                renderOpts()
            }
            val prm = LinearLayout.LayoutParams(-1, -2)
            prm.bottomMargin = d(8)
            optBox.addView(row, prm)
        }
        val need = p.opts.getOrNull(sel)?.size ?: 0L
        val free = dir.usableSpace
        val ok = need <= 0 || free > need * 1.05
        sizeTxt.text = "预计占用：" + (if (need > 0) human(need) else "大小未知（下起来才知道）") +
            "    手机剩余：" + human(free)
        sizeTxt.setTextColor(if (ok) UiTheme.TEXT else UiTheme.WARN)
    }

    private fun human(n: Long): String {
        if (n <= 0) return "0B"
        val u = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = n.toDouble()
        var i = 0
        while (v >= 1024 && i < u.size - 1) {
            v /= 1024
            i++
        }
        return if (i == 0) String.format("%.0f%s", v, u[i]) else String.format("%.1f%s", v, u[i])
    }

    // ---------- 探测 ----------
    private fun doProbe() {
        val u = urlIn.text.toString().trim()
        if (u.isEmpty()) {
            fail("链接是空的：先把地址打进来，或点「粘贴」")
            return
        }
        probe = null
        errTxt.visibility = View.GONE
        statusTxt.text = "正在探测…"
        renderOpts()
        thread {
            var ok: Probe? = null
            var err: String? = null
            try {
                ok = probeUrl(u)
            } catch (e: Exception) {
                err = e.message ?: e.toString()
            }
            val p = ok
            val msg = err
            main.post {
                if (p != null) {
                    probe = p
                    sel = 0
                    statusTxt.text = "检测完成，选一档就能下"
                    renderOpts()
                } else {
                    fail(msg ?: "未知错误")
                }
            }
        }
    }

    private fun conn(u: String, method: String = "GET", range: String? = null): HttpURLConnection {
        val c = URL(u).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = true
        c.requestMethod = method
        c.connectTimeout = 12000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SmartToolbox")
        if (range != null) c.setRequestProperty("Range", range)
        return c
    }

    private fun probeUrl(u: String): Probe {
        val c = conn(u, "HEAD")
        val code = c.responseCode
        val type = (c.contentType ?: "").lowercase()
        var len = c.contentLengthLong
        var ranges = (c.getHeaderField("Accept-Ranges") ?: "").contains("bytes")
        val disp = c.getHeaderField("Content-Disposition")
        if (code >= 400) throw Exception("HTTP " + code + " " + c.responseMessage + "\n地址：" + u)
        if (len <= 0) {
            try {
                val c2 = conn(u, "GET", "bytes=0-0")
                if (c2.responseCode in 200..299) {
                    val cr = c2.getHeaderField("Content-Range")
                    if (cr != null && cr.contains("/")) {
                        len = cr.substringAfterLast("/").trim().toLongOrNull() ?: len
                        ranges = true
                    } else if (c2.contentLengthLong > 0) {
                        len = c2.contentLengthLong
                    }
                }
                c2.disconnect()
            } catch (e: Exception) {
            }
        }
        if (type.contains("text/html") || (len <= 0 && !ranges && u.endsWith("/"))) {
            c.disconnect()
            return scanPage(u)
        }
        val name = fromDisp(disp) ?: u.substringAfterLast("/").substringBefore("?").ifEmpty { "下载文件" }
        c.disconnect()
        return Probe(
            name, "文件 · " + (if (type.isEmpty()) "类型未知" else type),
            listOf(Opt(name + " · " + human(len) + (if (ranges) " · 可多线程" else " · 单线程"), u, len, ranges))
        )
    }

    private fun scanPage(u: String): Probe {
        val c = conn(u, "GET")
        if (c.responseCode >= 400) throw Exception("HTTP " + c.responseCode + " " + c.responseMessage)
        val buf = ByteArray(512 * 1024)
        var n = 0
        c.inputStream.use { ins ->
            while (n < buf.size) {
                val r = ins.read(buf, n, buf.size - n)
                if (r <= 0) break
                n += r
            }
        }
        c.disconnect()
        val html = String(buf, 0, n, Charsets.UTF_8)
        val re = Regex("https?://[^\"'<>\\s]+\\.(?:mp4|m4v|webm|m3u8|mp3|m4a)", RegexOption.IGNORE_CASE)
        val seen = LinkedHashSet<String>()
        for (m in re.findAll(html)) {
            seen.add(m.value.replace("\\/", "/"))
            if (seen.size >= 6) break
        }
        if (seen.isEmpty()) {
            throw Exception(
                "这个地址返回的是网页（HTTP 200 · 已读前 " + human(n.toLong()) + "），页里没找到能直接下的视频。\n" +
                    "B 站 / YouTube / 抖音这类要解析的站，请在电脑端「超级下载」里下（那边用 yt-dlp，能列清晰度）。"
            )
        }
        val opts = seen.mapIndexed { i, s ->
            Opt("网页里的视频 " + (i + 1) + " · " + s.substringAfterLast("/").take(26) + "（大小未知）", s, 0, true)
        }
        return Probe("网页里找到 " + opts.size + " 个视频", "网页扫描 · " + u.take(40), opts)
    }

    private fun fromDisp(d: String?): String? {
        if (d == null) return null
        val m = Regex("filename\\*?=(?:UTF-8'')?\"?([^\";]+)", RegexOption.IGNORE_CASE).find(d) ?: return null
        return try {
            URLDecoder.decode(m.groupValues[1].trim('"'), "UTF-8")
        } catch (e: Exception) {
            m.groupValues[1]
        }
    }

    // ---------- 下载 ----------
    private fun start() {
        val p = probe
        if (p == null) {
            fail("还没检测：先点「检测」，看清能下什么再点开始")
            return
        }
        val o = p.opts.getOrNull(sel) ?: return
        if (job != null && !job!!.finished && !job!!.dead) {
            toast("正在下，先取消再换")
            return
        }
        if (o.size > 0 && dir.usableSpace < o.size * 1.05) {
            fail("空间不够：要 " + human(o.size) + "，手机只剩 " + human(dir.usableSpace))
            return
        }
        dir.mkdirs()
        val base = safeName(o.url.substringAfterLast("/").substringBefore("?").ifEmpty { "下载文件" })
        var f = File(dir, base)
        var k = 1
        while (f.exists()) {
            val ext = if (base.contains(".")) "." + base.substringAfterLast(".") else ""
            f = File(dir, base.removeSuffix(ext) + "(" + k + ")" + ext)
            k++
        }
        val j = Job(o, f)
        job = j
        errTxt.visibility = View.GONE
        statusTxt.text = "准备下载…"
        goBtn.alpha = 0.5f
        cancelBtn.alpha = 1f
        thread { runJob(j) }
    }

    private fun safeName(s: String): String {
        val bad = "\\/:*?\"<>|"
        val out = s.map { if (bad.indexOf(it) >= 0) '_' else it }.joinToString("").take(80)
        return if (out.isEmpty()) "下载文件" else out
    }

    private fun runJob(j: Job) {
        val started = System.currentTimeMillis()
        try {
            if (j.opt.ranges) multi(j, 4) else single(j)
            if (j.dead) {
                main.post {
                    statusTxt.text = "已取消"
                    goBtn.alpha = 1f
                }
                return
            }
            val sec = ((System.currentTimeMillis() - started) / 1000.0).coerceAtLeast(0.1)
            j.finished = true
            main.post {
                prog.progress = 1000
                statusTxt.text = "完成 · " + human(j.done.get()) + " · 用 " + String.format("%.1f", sec) +
                    "s · 存到 " + j.file.absolutePath
                goBtn.alpha = 1f
            }
        } catch (e: Exception) {
            main.post {
                fail("下载中途断了：\n" + (e.message ?: e.toString()))
                goBtn.alpha = 1f
            }
        }
    }

    private fun tick(j: Job, started: Long) {
        val t = j.total.get()
        val dn = j.done.get()
        val sec = ((System.currentTimeMillis() - started) / 1000.0).coerceAtLeast(0.2)
        val sp = (dn / sec).toLong()
        val eta = if (sp > 0 && t > dn) (t - dn) / sp else 0
        prog.progress = if (t > 0) (dn * 1000 / t).toInt().coerceIn(0, 1000) else 0
        statusTxt.text = "下载中 · " + (if (t > 0) String.format("%.1f%%", dn * 100.0 / t) else "…") +
            " · " + human(dn) + (if (t > 0) " / " + human(t) else "") +
            " · " + human(sp) + "/s" + (if (eta > 0) " · 剩 " + eta + "s" else "")
    }

    private fun single(j: Job) {
        val c = conn(j.opt.url, "GET")
        if (c.responseCode >= 400) throw Exception("HTTP " + c.responseCode + " " + c.responseMessage)
        if (c.contentLengthLong > 0) j.total.set(c.contentLengthLong)
        val started = System.currentTimeMillis()
        var last = 0L
        c.inputStream.use { ins ->
            RandomAccessFile(j.file, "rw").use { out ->
                out.setLength(0)
                val buf = ByteArray(256 * 1024)
                while (!j.dead) {
                    val r = ins.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                    j.done.addAndGet(r.toLong())
                    val now = System.currentTimeMillis()
                    if (now - last > 400) {
                        last = now
                        val snap = j
                        main.post { tick(snap, started) }
                    }
                }
            }
        }
        c.disconnect()
        main.post { tick(j, started) }
    }

    private fun multi(j: Job, n: Int) {
        var total = j.total.get()
        if (total <= 0) {
            val c = conn(j.opt.url, "GET", "bytes=0-0")
            val cr = c.getHeaderField("Content-Range")
            if (cr != null && cr.contains("/")) total = cr.substringAfterLast("/").trim().toLongOrNull() ?: 0
            c.disconnect()
            j.total.set(total)
        }
        if (total <= 0) {
            single(j)
            return
        }
        RandomAccessFile(j.file, "rw").use { it.setLength(total) }
        val started = System.currentTimeMillis()
        val part = total / n
        val errs = Collections.synchronizedList(ArrayList<String>())
        val workers = ArrayList<Thread>()
        for (i in 0 until n) {
            val from = i * part
            val to = if (i == n - 1) total - 1 else (i + 1) * part - 1
            val t = Thread {
                var tries = 0
                while (tries < 3 && !j.dead) {
                    tries++
                    try {
                        val c = conn(j.opt.url, "GET", "bytes=" + from + "-" + to)
                        if (c.responseCode !in 200..299) throw Exception("HTTP " + c.responseCode)
                        c.inputStream.use { ins ->
                            RandomAccessFile(j.file, "rw").use { out ->
                                out.seek(from)
                                val buf = ByteArray(128 * 1024)
                                while (true) {
                                    if (j.dead) return@Thread
                                    val r = ins.read(buf)
                                    if (r <= 0) break
                                    out.write(buf, 0, r)
                                    j.done.addAndGet(r.toLong())
                                }
                            }
                        }
                        c.disconnect()
                        return@Thread
                    } catch (e: Exception) {
                        if (tries >= 3) errs.add("分片 " + (i + 1) + "：" + (e.message ?: e.toString()))
                    }
                }
            }
            workers.add(t)
            t.start()
        }
        while (workers.any { it.isAlive }) {
            if (j.dead) break
            Thread.sleep(300)
            val snap = j
            main.post { tick(snap, started) }
        }
        if (errs.isNotEmpty()) throw Exception("有分片没下完：" + errs.joinToString("; "))
        main.post { tick(j, started) }
    }
}
