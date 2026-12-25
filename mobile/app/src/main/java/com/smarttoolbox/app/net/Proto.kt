package com.smarttoolbox.app.net

import org.json.JSONObject
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * 电脑端和手机端共用的报文格式，跟 pc/net/proto.py 一行不差：
 * 4 字节大端「头有多长」+ 一段 UTF-8 的 JSON 头 + 可选的一段二进制（长度写在头里的 len）。
 * 两边谁先写完一整条，谁就 flush，另一头按同样的顺序拆。
 */
object Proto {

    const val PORT = 45789            // 正式通道
    const val DISCOVERY_PORT = 45790  // 找设备的广播口
    const val TAG = "SMARTTOOLBOX"    // 广播串的开头，防止把别的软件当成自己人
    const val PROTO = 1
    const val CHUNK = 128 * 1024      // 传文件时一块 128KB
    const val MAX_HEADER = 64 * 1024

    /** 发一条：头里自动补上 len（二进制段多长） */
    @Synchronized
    fun send(out: OutputStream, head: JSONObject, payload: ByteArray? = null) {
        head.put("len", payload?.size ?: 0)
        val fixed = head.toString().toByteArray(Charsets.UTF_8)
        if (fixed.size > MAX_HEADER) throw IOException("头部太大")
        val buf = ByteBuffer.allocate(4 + fixed.size)
        buf.putInt(fixed.size)
        buf.put(fixed)
        out.write(buf.array())
        if (payload != null && payload.isNotEmpty()) out.write(payload)
        out.flush()
    }

    /** 读一条的头部；对端正常关闭时返回 null */
    fun readHead(ins: DataInputStream): JSONObject? {
        val n = try {
            ins.readInt()
        } catch (e: Exception) {
            return null
        }
        if (n <= 0 || n > MAX_HEADER) throw IOException("头部长度不对：$n")
        val b = ByteArray(n)
        ins.readFully(b)
        return JSONObject(String(b, Charsets.UTF_8))
    }

    /** 读完这一条后面跟的二进制段 */
    fun readPayload(ins: DataInputStream, head: JSONObject): ByteArray {
        val n = head.optInt("len", 0)
        if (n <= 0) return ByteArray(0)
        val b = ByteArray(n)
        ins.readFully(b)
        return b
    }

    /** 大文件一块块读：一边读一边往回调，别整份塞内存 */
    fun readStream(ins: DataInputStream, head: JSONObject, sink: (ByteArray, Int) -> Unit) {
        var left = head.optInt("len", 0)
        val buf = ByteArray(CHUNK)
        while (left > 0) {
            val n = minOf(left, buf.size)
            ins.readFully(buf, 0, n)
            sink(buf, n)
            left -= n
        }
    }
}
