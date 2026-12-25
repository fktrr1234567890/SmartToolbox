package com.smarttoolbox.app.net

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import com.smarttoolbox.app.service.RemoteService
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 手机这一头的「一根线」：连上电脑之后全靠它收发。
 *
 * 电脑是服务端，手机是客户端。绑定有两条路，跟电脑端面板里的两种方法对应：
 *   ① 输六位数配对码；② 同一 Wi-Fi 里自动发现（电脑每 3 秒喊一声）。
 * 绑定成功后电脑会给一个 token，存起来，下次连上去直接算已绑定。
 *
 * 传文件、投屏、遥控都走同一条连接，消息格式见 Proto.kt。
 */
object Link {

    /** 界面挂这个回调收消息：ev 是事件名，d 是附带的数据 */
    interface Watch {
        fun onLink(ev: String, d: JSONObject?)
    }

    const val EV_STATE = "state"        // 连接状态变了
    const val EV_PAIRED = "paired"      // 绑定成功
    const val EV_INFO = "info"          // 电脑回了句话（hi/err）
    const val EV_FILE = "file"          // 收完一个文件
    const val EV_FILE_START = "file_start"
    const val EV_FRAME = "frame"        // 电脑画面来了一帧
    const val EV_SCREEN = "screen"      // 投屏开始/结束
    const val EV_INPUT = "input"        // 谁遥控了谁

    private const val PREFS = "link"
    private const val K_IP = "ip"
    private const val K_TOKEN = "token"
    private const val K_DEV = "device"

    private val watchers = CopyOnWriteArrayList<Watch>()
    private val ui = Handler(Looper.getMainLooper())

    @Volatile
    var connected = false
        private set

    /** 电脑那边给出的名字，连上之后才有 */
    @Volatile
    var pcName = ""
    /** 最近一条提示，界面上那行小字就显示它 */
    @Volatile
    var lastLine = "还没连上电脑"
    /** 电脑说它能不能被遥控（没有 xdotool 之类就不行） */
    @Volatile
    var remoteOk = false
    /** 电脑画面最新一帧，投屏页直接拿来画 */
    @Volatile
    var pcFrame: Bitmap? = null
    /** 手机正在往电脑推画面 */
    @Volatile
    var casting = false

    private var sock: Socket? = null
    private var out: DataOutputStream? = null
    private var ins: DataInputStream? = null
    private var reader: Thread? = null
    private val sendLock = Any()
    private var curIp = ""

    // ---------------- 给界面用的小工具 ----------------
    fun watch(w: Watch) {
        if (!watchers.contains(w)) watchers.add(w)
    }

    fun unwatch(w: Watch) {
        watchers.remove(w)
    }

    private fun emit(ev: String, d: JSONObject? = null) {
        ui.post { watchers.toList().forEach { runCatching { it.onLink(ev, d) } } }
    }

    private fun line(s: String) {
        lastLine = s
        emit(EV_INFO, JSONObject().put("msg", s))
    }

    fun deviceName(ctx: Context): String {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val n = p.getString(K_DEV, null)
        if (!n.isNullOrBlank()) return n
        val name = (Build.MODEL ?: "手机").trim()
        p.edit().putString(K_DEV, name).apply()
        return name
    }

    fun savedIp(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(K_IP, "") ?: ""

    private fun savedToken(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(K_TOKEN, "") ?: ""

    /** 接收文件夹：不用申请存储权限也能写，卸载应用一起清 */
    fun inbox(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val d = File(base, "received")
        if (!d.exists()) d.mkdirs()
        return d
    }

    // ---------------- 连 ----------------
    /**
     * 连电脑。code 传空就是「我已经绑过了，拿 token 直接进」。
     * 结果回到主线程。
     */
    fun connect(ctx: Context, ip: String, code: String?, done: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        Thread {
            var ok = false
            var why = "连不上"
            try {
                close()
                val s = Socket()
                s.connect(InetSocketAddress(ip, Proto.PORT), 4000)
                s.tcpNoDelay = true
                sock = s
                out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                ins = DataInputStream(BufferedInputStream(s.getInputStream()))
                curIp = ip

                val hello = JSONObject()
                    .put("t", "hello")
                    .put("name", deviceName(app))
                    .put("proto", Proto.PROTO)
                    .put("token", savedToken(app))
                write(hello)

                // 电脑先说 hi：告诉我它叫什么、我算不算已绑定
                val hi = Proto.readHead(ins!!) ?: throw IllegalStateException("电脑没应答")
                if (hi.optString("t") != "hi") throw IllegalStateException(hi.optString("msg", "对不上话"))
                pcName = hi.optString("name", "电脑")
                remoteOk = hi.optBoolean("remote", false)
                val known = hi.optBoolean("paired", false)

                if (!known) {
                    val c = (code ?: "").trim()
                    if (c.isEmpty()) throw IllegalStateException("这台电脑还没记住你，要输六位配对码")
                    write(JSONObject().put("t", "pair").put("code", c))
                    val r = Proto.readHead(ins!!) ?: throw IllegalStateException("配对没回应")
                    if (r.optString("t") == "err") throw IllegalStateException(r.optString("msg", "配对码不对"))
                    if (r.optString("t") != "paired") throw IllegalStateException("配对没成功")
                    val token = r.optString("token", "")
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString(K_IP, ip).putString(K_TOKEN, token).apply()
                    emit(EV_PAIRED, JSONObject().put("token", token).put("name", pcName))
                } else {
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString(K_IP, ip).apply()
                }

                connected = true
                ok = true
                why = "已连上 " + pcName
                startReader(app)
                line(why)
                emit(EV_STATE, JSONObject().put("on", true).put("name", pcName))
            } catch (e: Exception) {
                why = e.message ?: e.javaClass.simpleName
                close()
                line("没连上：" + why)
                emit(EV_STATE, JSONObject().put("on", false))
            }
            ui.post { done(ok, why) }
        }.start()
    }

    /** 应用一打开就悄悄重连上次那台电脑，失败也不打扰用户 */
    fun autoConnect(ctx: Context) {
        val ip = savedIp(ctx)
        if (ip.isEmpty() || connected) return
        connect(ctx, ip, null) { _, _ -> }
    }

    fun disconnect() {
        close()
        line("已断开")
        emit(EV_STATE, JSONObject().put("on", false))
    }

    private fun close() {
        connected = false
        casting = false
        runCatching { sock?.close() }
        sock = null
        out = null
        ins = null
        reader = null
    }

    private fun write(h: JSONObject, payload: ByteArray? = null) {
        val o = out ?: throw IllegalStateException("还没连上")
        synchronized(sendLock) { Proto.send(o, h, payload) }
    }

    // ---------------- 收 ----------------
    private fun startReader(app: Context) {
        val t = Thread {
            try {
                while (connected) {
                    val head = Proto.readHead(ins!!) ?: break
                    handle(app, head)
                }
            } catch (_: Exception) {
            } finally {
                val was = connected
                close()
                if (was) {
                    line("和电脑断开了")
                    emit(EV_STATE, JSONObject().put("on", false))
                }
            }
        }
        t.isDaemon = true
        reader = t
        t.start()
    }

    private fun handle(app: Context, h: JSONObject) {
        when (h.optString("t")) {
            "err" -> line(h.optString("msg", "电脑说不行"))

            "file_begin" -> recvFile(app, h)

            "file_ok" -> line("电脑收到了：" + h.optString("name") + h.optString("note"))

            "frame" -> {
                val b = Proto.readPayload(ins!!, h)
                if (b.isNotEmpty()) {
                    val im = BitmapFactory.decodeByteArray(b, 0, b.size)
                    if (im != null) {
                        pcFrame = im
                        emit(EV_FRAME, null)
                    }
                }
            }

            "screen_on" -> {
                // 电脑要来看手机画面：界面会去申请录屏授权
                emit(EV_SCREEN, JSONObject().put("on", true).put("who", "pc"))
            }

            "screen_off" -> {
                casting = false
                emit(EV_SCREEN, JSONObject().put("on", false))
            }

            "input" -> {
                val kind = h.optString("kind")
                val nx = h.optDouble("x", 0.0).toFloat()
                val ny = h.optDouble("y", 0.0).toFloat()
                val svc = RemoteService.me
                if (svc == null) {
                    runCatching {
                        write(JSONObject().put("t", "err").put("msg", "手机还没开无障碍，点不进去"))
                    }
                } else {
                    svc.doInput(kind, nx, ny, h.optString("key"), h.optString("text"))
                }
                emit(EV_INPUT, JSONObject().put("kind", kind))
            }

            "pong" -> Unit

            "files" -> emit(EV_INFO, h)

            else -> Unit
        }
    }

    // ---------------- 文件 ----------------
    /** 手机发给电脑：先报名字和大小，再一块块塞 */
    fun sendFile(ctx: Context, uri: Uri, done: (Boolean, String) -> Unit) {
        val app = ctx.applicationContext
        Thread {
            var ok = false
            var why = ""
            try {
                if (!connected) throw IllegalStateException("先连上电脑")
                val name = displayName(app, uri)
                val size = sizeOf(app, uri)
                write(JSONObject().put("t", "file_begin").put("name", name).put("size", size))
                val input = app.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("这个文件打不开")
                input.use { i ->
                    val buf = ByteArray(Proto.CHUNK)
                    var sent = 0L
                    while (true) {
                        val n = i.read(buf)
                        if (n <= 0) break
                        val part = if (n == buf.size) buf else buf.copyOf(n)
                        write(JSONObject().put("t", "file_chunk"), part)
                        sent += n
                        if (size > 0) {
                            emit(EV_INFO, JSONObject().put("progress", (sent * 100 / size).toInt())
                                .put("msg", "发给电脑 $sent / $size"))
                        }
                    }
                }
                ok = true
                why = "已发给电脑：" + name
                line(why)
            } catch (e: Exception) {
                why = e.message ?: "发失败"
                line("发失败：" + why)
            }
            ui.post { done(ok, why) }
        }.start()
    }

    private fun displayName(ctx: Context, uri: Uri): String {
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) {
                    val n = c.getString(i)
                    if (!n.isNullOrBlank()) return n
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    private fun sizeOf(ctx: Context, uri: Uri): Long {
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.SIZE)
                if (i >= 0 && c.moveToFirst() && !c.isNull(i)) return c.getLong(i)
            }
        }
        return 0L
    }

    /** 电脑发来的文件：落地 → 顺手转成通用格式 */
    private fun recvFile(app: Context, h: JSONObject) {
        val name = (h.optString("name").ifBlank { "file" })
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val size = h.optLong("size", 0)
        var dest = File(inbox(app), name)
        var i = 2
        while (dest.exists()) {
            dest = File(inbox(app), "${dest.nameWithoutExtension}-$i.${Conv.extOf(name)}")
            i++
        }
        emit(EV_FILE_START, JSONObject().put("name", name).put("size", size))
        var got = 0L
        try {
            FileOutputStream(dest).use { fos ->
                var left = size
                while (left > 0) {
                    // 电脑是一块一块单独封包发的，这里也得按包拆，不能当成一整条流读
                    val h2 = Proto.readHead(ins!!) ?: break
                    if (h2.optString("t") != "file_chunk") break
                    val chunk = Proto.readPayload(ins!!, h2)
                    if (chunk.isEmpty()) break
                    val n = minOf(left, chunk.size.toLong()).toInt()
                    fos.write(chunk, 0, n)
                    left -= n
                    got += n
                    if (size > 0 && (got % (512 * 1024)) < Proto.CHUNK) {
                        emit(EV_INFO, JSONObject().put("progress", (got * 100 / size).toInt())
                            .put("msg", "收回来的 $got / $size"))
                    }
                }
            }
        } catch (e: Exception) {
            line("收一半断了：" + (e.message ?: ""))
            runCatching { dest.delete() }
            return
        }

        val r = Conv.convert(app, dest)
        line("收到：" + r.file.name + r.note)
        emit(
            EV_FILE,
            JSONObject().put("name", r.file.name)
                .put("path", r.file.absolutePath)
                .put("size", r.file.length())
                .put("note", r.note)
        )
    }

    /** 让电脑把它接收文件夹里有什么报一遍 */
    fun listPc(ctx: Context) {
        runCatching { write(JSONObject().put("t", "list")) }
    }

    // ---------------- 投屏 ----------------
    /** 看电脑屏幕：让电脑开始发帧 */
    fun askPcScreen(on: Boolean) {
        runCatching { write(JSONObject().put("t", if (on) "screen_on" else "screen_off")) }
        if (!on) pcFrame = null
        emit(EV_SCREEN, JSONObject().put("on", on).put("who", "pc"))
    }

    /** 手机画面往电脑推（ScreenCast 服务在抓，这里只负责发） */
    fun pushFrame(jpeg: ByteArray, w: Int, hh: Int) {
        if (!connected) return
        runCatching { write(JSONObject().put("t", "frame").put("w", w).put("h", hh), jpeg) }
    }

    /** 遥控电脑：坐标是 0~1 的比例，电脑自己换算成像素 */
    fun remote(kind: String, nx: Float = 0f, ny: Float = 0f, key: String = "", text: String = "") {
        val h = JSONObject().put("t", "input").put("kind", kind).put("x", nx.toDouble()).put("y", ny.toDouble())
        if (key.isNotEmpty()) h.put("key", key)
        if (text.isNotEmpty()) h.put("text", text)
        runCatching { write(h) }
    }

    // ---------------- 找设备 ----------------
    data class Found(val name: String, val ip: String, val code: String)

    /**
     * 同一 Wi-Fi 里找电脑：广播一声 WHO，电脑会回「我叫什么、配对码多少、端口」。
     * 顺带报一声 HERE，电脑的"附近看到的手机"里就会出现这台机器。
     */
    fun discover(ctx: Context, waitMs: Int = 1600): List<Found> {
        val found = LinkedHashMap<String, Found>()
        val name = deviceName(ctx)
        var ds: DatagramSocket? = null
        try {
            ds = DatagramSocket()
            ds.broadcast = true
            ds.soTimeout = 400
            val who = "${Proto.TAG}|WHO".toByteArray()
            val here = "${Proto.TAG}|HERE|$name|${Proto.PORT}|".toByteArray()
            val targets = broadcastAddresses()
            for (a in targets) {
                runCatching { ds.send(DatagramPacket(who, who.size, a, Proto.DISCOVERY_PORT)) }
                runCatching { ds.send(DatagramPacket(here, here.size, a, Proto.DISCOVERY_PORT)) }
            }
            val until = System.currentTimeMillis() + waitMs
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < until) {
                val p = DatagramPacket(buf, buf.size)
                try {
                    ds.receive(p)
                } catch (_: Exception) {
                    continue
                }
                val txt = String(p.data, 0, p.length)
                if (!txt.startsWith(Proto.TAG)) continue
                // 电脑回的是：TAG|电脑名|配对码|端口
                val parts = txt.split("|")
                if (parts.size < 4) continue
                val nm = parts[1]
                if (nm == "WHO" || nm == "HERE") continue
                val code = parts[2]
                val ip = p.address?.hostAddress ?: continue
                found[ip] = Found(nm, ip, code)
                emit(EV_INFO, JSONObject().put("name", nm).put("ip", ip))
            }
        } catch (_: Exception) {
        } finally {
            runCatching { ds?.close() }
        }
        return found.values.toList()
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val list = ArrayList<InetAddress>()
        runCatching { list.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val ifs = java.net.NetworkInterface.getNetworkInterfaces()
            for (nif in ifs) {
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    val b = ia.broadcast ?: continue
                    if (!list.contains(b)) list.add(b)
                }
            }
        }
        return list
    }
}
