package com.smarttoolbox.app.page

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.smarttoolbox.app.net.Link
import com.smarttoolbox.app.service.ScreenCast
import com.smarttoolbox.app.ui.UiTheme
import org.json.JSONObject
import java.io.File

/**
 * 「PC 与手机 互联」的手机界面：绑定 / 传文件 / 投屏 / 遥控 四个页签 + 底下一行日志。
 * 从首页的六个入口点进来，点哪个就落在哪一页。
 *
 * 所有网络活都在 Link.kt 里，这里只管按钮、输入框、列表和画面。
 */
class LinkPage(private val act: Activity) : FrameLayout(act), Link.Watch {

    companion object {
        const val REQ_CAST = 401
        const val REQ_FILE = 402
        val TABS = listOf("绑定", "传文件", "投屏", "遥控")
    }

    private val d = act.resources.displayMetrics.density

    private val titleBar: LinearLayout
    private val tabBar: LinearLayout
    private val body: LinearLayout
    private val logLine: TextView
    private val statusLine: TextView

    private var tab = 0
    private val tabButtons = ArrayList<TextView>()
    private var pendingCastAsk = false

    // 投屏页上的画面
    private var screenView: ImageView? = null

    // 自动发现结果的容器
    private var foundBox: LinearLayout? = null

    init {
        setBackgroundColor(UiTheme.BG)
        isClickable = true

        val col = LinearLayout(act)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(p(16), p(10), p(16), p(8))
        addView(col, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // ---- 标题行 ----
        titleBar = LinearLayout(act)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        col.addView(titleBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, p(48)))

        val back = pill("返回", false)
        back.setOnClickListener { hide() }
        titleBar.addView(back, LinearLayout.LayoutParams(p(64), p(40)))

        val t = TextView(act)
        t.text = "PC · 手机 互联"
        t.setTextColor(UiTheme.TEXT)
        t.textSize = 17f
        t.typeface = UiTheme.bold()
        val tp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        tp.leftMargin = p(12)
        titleBar.addView(t, tp)

        statusLine = TextView(act)
        statusLine.setTextColor(UiTheme.SUB)
        statusLine.textSize = 10f
        statusLine.gravity = Gravity.END
        titleBar.addView(statusLine)

        // ---- 页签 ----
        tabBar = LinearLayout(act)
        tabBar.orientation = LinearLayout.HORIZONTAL
        col.addView(tabBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, p(44)))
        TABS.forEachIndexed { i, name ->
            val b = pill(name, i == tab)
            b.setOnClickListener { switch(i) }
            val lp = LinearLayout.LayoutParams(0, p(36), 1f)
            if (i > 0) lp.leftMargin = p(6)
            tabBar.addView(b, lp)
            tabButtons.add(b)
        }

        // ---- 内容 ----
        val sv = ScrollView(act)
        sv.isFillViewport = true
        body = LinearLayout(act)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(0, p(8), 0, p(8))
        sv.addView(body, ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(sv, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        // ---- 日志 ----
        logLine = TextView(act)
        logLine.setTextColor(UiTheme.MUTED)
        logLine.textSize = 10f
        logLine.maxLines = 2
        logLine.text = Link.lastLine
        col.addView(logLine, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        Link.watch(this)
        rebuild()
        refreshStatus()
    }

    // ---------------- 小零件 ----------------
    private fun p(v: Int): Int = (v * d).toInt()

    private fun bg(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable {
        val g = GradientDrawable()
        g.cornerRadius = UiTheme.dp(act, radiusDp)
        g.setColor(fill)
        if (stroke != 0) g.setStroke(p(1), stroke)
        return g
    }

    private fun pill(text: String, on: Boolean): TextView {
        val v = TextView(act)
        v.text = text
        v.gravity = Gravity.CENTER
        v.textSize = 12f
        v.isClickable = true
        v.setTextColor(if (on) Color.WHITE else UiTheme.SUB)
        v.background = bg(if (on) UiTheme.ACCENT else UiTheme.CARD, if (on) 0 else UiTheme.STROKE, 18f)
        v.typeface = if (on) UiTheme.bold() else UiTheme.normal()
        return v
    }

    private fun section(text: String) {
        val v = TextView(act)
        v.text = text
        v.setTextColor(UiTheme.SUB)
        v.textSize = 11.5f
        v.typeface = UiTheme.bold()
        val lp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = p(12)
        lp.bottomMargin = p(6)
        body.addView(v, lp)
    }

    private fun note(text: String, color: Int = UiTheme.MUTED) {
        val v = TextView(act)
        v.text = text
        v.setTextColor(color)
        v.textSize = 10.5f
        v.setLineSpacing(p(3).toFloat(), 1f)
        body.addView(v, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(act)
        c.orientation = LinearLayout.VERTICAL
        c.background = bg(UiTheme.CARD, UiTheme.STROKE, 14f)
        c.setPadding(p(12), p(10), p(12), p(10))
        val lp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = p(6)
        body.addView(c, lp)
        return c
    }

    private fun row(container: LinearLayout, left: String, right: String, onTap: (() -> Unit)? = null) {
        val r = LinearLayout(act)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(p(10), p(9), p(10), p(9))
        r.background = bg(UiTheme.CARD_2, UiTheme.STROKE, 10f)
        if (onTap != null) {
            r.isClickable = true
            r.setOnClickListener { onTap() }
        }
        val a = TextView(act)
        a.text = left
        a.setTextColor(UiTheme.TEXT)
        a.textSize = 11f
        a.maxLines = 1
        r.addView(a, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val b = TextView(act)
        b.text = right
        b.setTextColor(UiTheme.MUTED)
        b.textSize = 10f
        r.addView(b)
        val lp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = p(6)
        container.addView(r, lp)
    }

    private fun input(hint: String, value: String = "", digits: Boolean = false): EditText {
        val e = EditText(act)
        e.hint = hint
        e.setText(value)
        e.setTextColor(UiTheme.TEXT)
        e.setHintTextColor(UiTheme.MUTED)
        e.textSize = 13f
        e.setSingleLine(true)
        e.background = bg(UiTheme.CARD_2, UiTheme.STROKE, 10f)
        e.setPadding(p(12), p(8), p(12), p(8))
        if (digits) e.inputType = InputType.TYPE_CLASS_NUMBER
        return e
    }

    private fun button(text: String, accent: Boolean, onTap: () -> Unit): TextView {
        val v = pill(text, accent)
        v.textSize = 11.5f
        v.setOnClickListener { onTap() }
        val lp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, p(42))
        lp.topMargin = p(8)
        body.addView(v, lp)
        return v
    }

    // ---------------- 页签内容 ----------------
    private fun rebuild() {
        tabButtons.forEachIndexed { i, b ->
            b.background = bg(if (i == tab) UiTheme.ACCENT else UiTheme.CARD, if (i == tab) 0 else UiTheme.STROKE, 18f)
            b.setTextColor(if (i == tab) Color.WHITE else UiTheme.SUB)
            b.typeface = if (i == tab) UiTheme.bold() else UiTheme.normal()
        }
        body.removeAllViews()
        screenView = null
        foundBox = null
        when (tab) {
            0 -> tabPair()
            1 -> tabFiles()
            2 -> tabScreen()
            else -> tabRemote()
        }
    }

    private fun tabPair() {
        section("方法一 · 输六位配对码（电脑面板上那六个数）")
        val c = card()
        val ipIn = input("电脑局域网地址，例如 192.168.1.8", Link.savedIp(act))
        c.addView(ipIn, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val codeIn = input("六位配对码", "", true)
        val clp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        clp.topMargin = p(8)
        c.addView(codeIn, clp)

        button("连接这台电脑", true) {
            val ip = ipIn.text.toString().trim()
            val code = codeIn.text.toString().trim()
            if (ip.isEmpty()) {
                say("先填电脑地址，或者点下面的自动发现")
            } else {
                say("正在连 $ip …")
                Link.connect(act, ip, code) { ok, why -> say(if (ok) "连上了：$why" else why) }
            }
        }

        section("方法二 · 同一 Wi-Fi 自动发现")
        note("电脑那边开着互联面板就会每 3 秒喊一声，这里点一下就能看到它。")
        button("找附近的电脑", false) {
            say("正在广播找电脑…")
            Thread {
                val list = Link.discover(act)
                act.runOnUiThread {
                    if (list.isEmpty()) {
                        say("没看到电脑。确认两台设备在同一个 Wi-Fi、电脑面开着互联面板")
                    } else {
                        say("找到 " + list.size + " 台，点名字直接连")
                        fillFound(list, ipIn, codeIn)
                    }
                }
            }.start()
        }
        val fb = card()
        foundBox = fb
        row(fb, "（还没找过）", "")

        section("已经绑定的设备")
        val saved = Link.savedIp(act)
        if (saved.isEmpty()) {
            note("还没有。绑定成功后电脑会给一个凭证存在手机里，下次打开自动连。")
        } else {
            val c2 = card()
            row(c2, saved, if (Link.connected) "已连上" else "点一下重连") {
                say("重连 $saved …")
                Link.connect(act, saved, null) { ok, why -> say(if (ok) "连上了：$why" else why) }
            }
        }

        button("忘掉这台电脑", false) {
            act.getSharedPreferences("link", 0).edit().clear().apply()
            Link.disconnect()
            say("已清掉保存的绑定")
            rebuild()
        }
    }

    private fun fillFound(list: List<Link.Found>, ipIn: EditText, codeIn: EditText) {
        val box: LinearLayout = foundBox ?: return
        box.removeAllViews()
        for (f in list) {
            row(box, f.name, f.ip) {
                ipIn.setText(f.ip)
                codeIn.setText(f.code)
                say("已填好 ${f.name}，点「连接这台电脑」")
            }
        }
    }

    private fun tabFiles() {
        section("发给电脑")
        note("点下面选文件，选完直接发。电脑那边收到会先转成通用格式再落地。")
        button("选文件发给电脑", true) {
            if (!Link.connected) {
                say("先到「绑定」页连上电脑")
                return@button
            }
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            act.startActivityForResult(i, REQ_FILE)
        }

        section("电脑发过来的文件")
        val dir = Link.inbox(act)
        val files = (dir.listFiles() ?: emptyArray()).filter { !it.name.startsWith(".") }
            .sortedByDescending { it.lastModified() }
        if (files.isEmpty()) {
            note("这里还是空的。电脑面板点「传文件 → 选文件」就会出现在这。")
        } else {
            val c = card()
            files.take(12).forEach { f -> row(c, f.name, size(f.length())) { openFile(f) } }
            note("存放位置：应用自己的接收文件夹，卸载应用会一起清掉。")
        }
    }

    private fun size(n: Long): String {
        var v = n.toDouble()
        val u = arrayOf("B", "KB", "MB", "GB")
        var i = 0
        while (v >= 1024 && i < 3) {
            v /= 1024; i++
        }
        return if (i == 0) "${n} B" else String.format("%.1f %s", v, u[i])
    }

    private fun openFile(f: File) {
        runCatching {
            val u = com.smarttoolbox.app.provider.FileShareProvider.uriFor(act, f.name)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(u, mime(f.name))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            act.startActivity(i)
        }.onFailure { say("这台手机上没有能打开它的应用") }
    }

    private fun mime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg", "png", "webp", "gif", "bmp" -> "image/*"
        "mp4", "mkv", "mov", "webm" -> "video/*"
        "mp3", "wav", "m4a", "ogg", "flac" -> "audio/*"
        "pdf" -> "application/pdf"
        "apk" -> "application/vnd.android.package-archive"
        "txt", "md", "json", "csv" -> "text/plain"
        else -> "*/*"
    }

    private fun tabScreen() {
        section("手机画面 → 电脑")
        note("第一次点会弹系统的「允许录屏」，同意之后画面就往电脑面板里走；点停止就断。")
        if (Link.casting) {
            button("停止投屏", false) { ScreenCast.end(act); say("停止投屏") }
        } else {
            button("投到电脑（允许录屏后开始）", true) { askCast() }
        }

        section("电脑画面 → 手机")
        button(if (Link.pcFrame == null) "看电脑屏幕" else "刷新/继续看", false) {
            if (!Link.connected) {
                say("先到「绑定」页连上电脑")
            } else {
                Link.askPcScreen(true)
                say("让电脑开始传画面了")
            }
        }
        val iv = ImageView(act)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        iv.setBackgroundColor(UiTheme.BG_DEEP)
        iv.background = bg(UiTheme.BG_DEEP, UiTheme.STROKE, 14f)
        val lp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, p(300))
        lp.topMargin = p(8)
        body.addView(iv, lp)
        screenView = iv
        iv.setImageBitmap(Link.pcFrame)

        button("停止看电脑", false) {
            Link.askPcScreen(false)
            iv.setImageBitmap(null)
            say("不让电脑再传了")
        }
    }

    private fun tabRemote() {
        section("手机遥控电脑")
        note("在这页的触控板上点哪，电脑就把鼠标放到哪；用电脑面板的「手机遥控这台电脑」开关也能随时关掉。")
        val pad = object : View(act) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                UiTheme.fillRound(canvas, 0f, 0f, width.toFloat(), height.toFloat(), UiTheme.dp(context, 14f), UiTheme.BG_DEEP)
                UiTheme.strokeRound(canvas, 1f, 1f, width - 1f, height - 1f, UiTheme.dp(context, 14f), UiTheme.STROKE, p(1).toFloat())
                UiTheme.text(canvas, "点这里 ＝ 点电脑对应的位置", width / 2f, height / 2f,
                    UiTheme.dp(context, 12f), UiTheme.MUTED, false, 1)
            }
        }
        pad.isClickable = true
        pad.setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                val nx = e.x / v.width.coerceAtLeast(1)
                val ny = e.y / v.height.coerceAtLeast(1)
                Link.remote("tap", nx, ny)
                say("点了电脑 (%.2f, %.2f)".format(nx, ny))
            }
            true
        }
        val plp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, p(170))
        plp.topMargin = p(6)
        body.addView(pad, plp)

        button("电脑上翻一滚轮", false) { Link.remote("scroll", 0.5f, 0.5f) }

        section("电脑遥控手机")
        val on = accessibilityOn()
        note(
            if (on) "无障碍已开启，电脑面板的「电脑遥控手机」那块点哪，这台手机就点哪。"
            else "还没开。点下面这个按钮会直接跳到系统的无障碍设置页，把「智能工具箱」打开再回来。"
        )
        button(if (on) "去系统设置里检查一下" else "去打开无障碍（系统设置页）", !on) {
            runCatching { act.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            say("在列表里找到「智能工具箱」打开它")
        }

        section("最近")
        note(if (Link.lastLine.isBlank()) "还没有操作记录" else Link.lastLine)
    }

    private fun accessibilityOn(): Boolean {
        val want = act.packageName + "/" + "com.smarttoolbox.app.service.RemoteService"
        val cur = Settings.Secure.getString(act.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return cur.split(':').any { it.equals(want, true) }
    }

    // ---------------- 投屏授权 ----------------
    fun askCast() {
        val mgr = act.getSystemService(Activity.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        act.startActivityForResult(mgr.createScreenCaptureIntent(), REQ_CAST)
    }

    fun handleActivityResult(req: Int, res: Int, data: Intent?) {
        if (req == REQ_CAST) {
            if (res == Activity.RESULT_OK && data != null) {
                ScreenCast.begin(act, res, data)
                say("开始把画面投给电脑")
                rebuild()
            } else {
                say("没给录屏权限，投屏没开始")
            }
            return
        }
        if (req == REQ_FILE) {
            if (res == Activity.RESULT_OK && data?.data != null) {
                val uri: Uri = data.data!!
                say("正在发…")
                Link.sendFile(act, uri) { ok, why -> say(if (ok) why else "发失败：$why") }
            }
            return
        }
    }

    // ---------------- 事件 ----------------
    override fun onLink(ev: String, info: JSONObject?) {
        post {
            when (ev) {
                Link.EV_INFO -> {
                    val m = info?.optString("msg") ?: ""
                    if (m.isNotEmpty()) logLine.text = m
                    refreshStatus()
                }
                Link.EV_STATE -> {
                    refreshStatus()
                    rebuild()
                }
                Link.EV_PAIRED -> {
                    refreshStatus()
                    say("绑定成功，这台电脑记住你了")
                }
                Link.EV_FILE -> {
                    say("收到：" + (info?.optString("name") ?: "") + (info?.optString("note") ?: ""))
                    if (tab == 1) rebuild()
                }
                Link.EV_FRAME -> {
                    val b: Bitmap? = Link.pcFrame
                    if (b != null) screenView?.setImageBitmap(b)
                }
                Link.EV_SCREEN -> {
                    val on = info?.optBoolean("on") ?: false
                    val who = info?.optString("who") ?: ""
                    if (who == "pc" && on) {
                        // 电脑要来看手机画面：录屏必须用户点同意，提示一下
                        pendingCastAsk = true
                        say("电脑要来看你的屏幕，点「投到电脑」同意一下就开始")
                        if (tab == 2) rebuild()
                    } else if (tab == 2) {
                        rebuild()
                    }
                }
                Link.EV_INPUT -> Unit
            }
        }
    }

    private fun refreshStatus() {
        statusLine.text = when {
            Link.connected -> "已连 " + Link.pcName
            else -> "未连接"
        }
        statusLine.setTextColor(if (Link.connected) 0xFF6FD08C.toInt() else UiTheme.MUTED)
    }

    private fun say(s: String) {
        logLine.text = s
    }

    fun switch(i: Int) {
        tab = i.coerceIn(0, TABS.size - 1)
        rebuild()
    }

    fun show(i: Int = 0) {
        visibility = View.VISIBLE
        switch(i)
        bringToFront()
    }

    fun hide() {
        visibility = View.GONE
    }

    fun onDestroy() {
        Link.unwatch(this)
    }
}
