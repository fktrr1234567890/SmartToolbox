package com.smarttoolbox.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import com.smarttoolbox.app.net.Link
import java.io.ByteArrayOutputStream

/**
 * 手机画面投到电脑：MediaProjection 抓屏 → 缩到宽 540 → JPEG 55 → 顺着 Link 发过去。
 * 抓屏必须先由界面弹系统那个"允许录屏"确认框拿到授权，这里只负责后续的活。
 */
class ScreenCast : Service() {

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotice()
        thread = HandlerThread("cast").also { it.start() }
        handler = Handler(thread!!.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>(EXTRA_DATA)
        if (data == null || code == 0) {
            stopSelf()
            return START_NOT_STICKY
        }
        start(code, data)
        return START_STICKY
    }

    private fun start(code: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = mgr.getMediaProjection(code, data) ?: run { stopSelf(); return }
        projection = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }, handler)

        val dm = resources.displayMetrics
        val sw = dm.widthPixels
        val sh = dm.heightPixels
        // 只抓小一号的图，够看又不至于把流量吃满
        val w = ((sw * 0.6f).toInt() / 2) * 2
        val h = ((sh * 0.6f).toInt() / 2) * 2
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = r
        display = mp.createVirtualDisplay(
            "smarttoolbox-cast", w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler
        )
        Link.casting = true

        r.setOnImageAvailableListener({ ir ->
            val img = try { ir.acquireLatestImage() } catch (t: Throwable) { null } ?: return@setOnImageAvailableListener
            try {
                val plane = img.planes[0]
                val rowStride = plane.rowStride
                val pixStride = plane.pixelStride
                val rowPadding = rowStride - pixStride * w
                val bmp = Bitmap.createBitmap(w + rowPadding / pixStride, h, Bitmap.Config.ARGB_8888)
                plane.buffer.rewind()
                bmp.copyPixelsFromBuffer(plane.buffer)
                val cut = Bitmap.createBitmap(bmp, 0, 0, w, h)
                if (cut !== bmp) bmp.recycle()
                val bos = ByteArrayOutputStream()
                cut.compress(Bitmap.CompressFormat.JPEG, 55, bos)
                cut.recycle()
                Link.pushFrame(bos.toByteArray(), w, h)
            } catch (_: Throwable) {
            } finally {
                img.close()
            }
        }, handler)
    }

    private fun startForegroundNotice() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CH_ID, "投屏", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH_ID)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        val n = b.setContentTitle("正在把手机画面投到电脑")
            .setContentText("在应用里点「停止」就会断")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTI_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTI_ID, n)
        }
    }

    override fun onDestroy() {
        Link.casting = false
        runCatching { display?.release() }
        runCatching { reader?.close() }
        runCatching { projection?.stop() }
        display = null
        reader = null
        projection = null
        runCatching { thread?.quitSafely() }
        super.onDestroy()
    }

    companion object {
        private const val CH_ID = "cast"
        private const val NOTI_ID = 21
        const val ACTION_STOP = "com.smarttoolbox.app.STOP_CAST"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"

        /** 界面拿到系统授权之后调它 */
        fun begin(ctx: Context, code: Int, data: Intent) {
            val i = Intent(ctx, ScreenCast::class.java)
                .putExtra(EXTRA_CODE, code)
                .putExtra(EXTRA_DATA, data)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }

        fun end(ctx: Context) {
            val i = Intent(ctx, ScreenCast::class.java).setAction(ACTION_STOP)
            runCatching { ctx.startService(i) }
        }
    }
}
