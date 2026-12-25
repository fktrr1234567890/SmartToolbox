package com.smarttoolbox.app

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * 权限页：进应用第一次就先扫一遍五项权限（存储 / 位置信息 / 麦克风 / 悬浮窗 / 消息），
 * 缺哪项就按哪项去要——运行时权限走系统授权弹窗，特殊权限直接跳系统设置对应的那个页面
 * （不是自制弹窗），回来再扫一遍。全都齐了就直接进主界面，这个页面一闪而过。
 */
class PermissionActivity : Activity() {

    private enum class Kind { RUNTIME, LOCATION, ALL_FILES, OVERLAY, NOTIFICATION }

    private class Item(
        val key: String,
        val title: String,
        val desc: String,
        val kind: Kind,
        val perms: Array<String> = emptyArray()
    )

    private companion object {
        const val REQ_RUNTIME = 1001      // 运行时权限（系统弹窗）
        const val REQ_PAGE = 1002         // 跳到系统设置页
    }

    private lateinit var container: LinearLayout
    private lateinit var tvSum: TextView
    private val rows = LinkedHashMap<String, View>()
    private val chain = ArrayList<String>()   // 「一键开启」的待办队列
    private var guiding = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permission)

        container = findViewById(R.id.perm_container)
        tvSum = findViewById(R.id.perm_sum)

        // 全都有 → 不耽误，直接进主界面
        if (allGranted()) {
            enterMain()
            return
        }

        buildRows()

        findViewById<TextView>(R.id.perm_all).setOnClickListener { startGuide() }
        findViewById<TextView>(R.id.perm_enter).setOnClickListener { enterMain() }
        findViewById<TextView>(R.id.perm_skip).setOnClickListener { enterMain() }
    }

    // ---------------- 五项权限的定义 ----------------

    private fun items(): List<Item> {
        val list = ArrayList<Item>()

        // 1. 存储：Android 13+ 是三个媒体权限；11~12 要「所有文件访问」；更早是读写存储
        val storage = when {
            Build.VERSION.SDK_INT >= 33 -> Item(
                "storage", "存储",
                "读取照片、视频、音频，用于文件整理、转换、提取",
                Kind.RUNTIME,
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
                )
            )
            Build.VERSION.SDK_INT >= 30 -> Item(
                "storage", "存储",
                "需要「所有文件访问」，才能整理整个手机里的文件",
                Kind.ALL_FILES
            )
            else -> Item(
                "storage", "存储",
                "读写手机文件，用于文件整理、转换、提取",
                Kind.RUNTIME,
                if (Build.VERSION.SDK_INT >= 29) {
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                } else {
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                }
            )
        }
        list.add(storage)

        // 2. 位置信息：定位权限 + 系统定位开关
        list.add(
            Item(
                "location", "位置信息",
                "附近的工具、同一网络的设备发现、本地天气",
                Kind.LOCATION,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        )

        // 3. 麦克风
        list.add(
            Item(
                "mic", "麦克风",
                "录音、语音输入、音频类工具",
                Kind.RUNTIME,
                arrayOf(Manifest.permission.RECORD_AUDIO)
            )
        )

        // 4. 悬浮窗：特殊权限，只能去系统设置那个开关页面开
        list.add(
            Item(
                "overlay", "悬浮窗",
                "在其他应用上面显示悬浮工具条，随时唤出",
                Kind.OVERLAY
            )
        )

        // 5. 消息（通知）：Android 13+ 先要系统弹窗，再要通知总开关
        list.add(
            Item(
                "notify", "消息",
                "处理进度、完成提醒，不会发广告",
                Kind.NOTIFICATION
            )
        )

        return list
    }

    private fun allGranted(): Boolean = items().all { granted(it) }

    private fun granted(item: Item): Boolean = when (item.kind) {
        Kind.RUNTIME -> item.perms.all { granted(it) }
        Kind.LOCATION -> item.perms.all { granted(it) } && locationOpened()
        Kind.ALL_FILES -> Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()
        Kind.OVERLAY -> Settings.canDrawOverlays(this)
        Kind.NOTIFICATION -> notificationsOn()
    }

    private fun granted(perm: String): Boolean =
        Build.VERSION.SDK_INT < 23 || checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun locationOpened(): Boolean = try {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    } catch (e: Exception) {
        false
    }

    private fun notificationsOn(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) return false
        if (Build.VERSION.SDK_INT < 24) return true
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.areNotificationsEnabled()
    }

    // ---------------- 列表 ----------------

    private fun buildRows() {
        container.removeAllViews()
        rows.clear()
        val inflater = LayoutInflater.from(this)
        for (item in items()) {
            val v = inflater.inflate(R.layout.item_permission, container, false)
            v.findViewById<TextView>(R.id.item_title).text = item.title
            v.findViewById<TextView>(R.id.item_desc).text = item.desc
            v.findViewById<TextView>(R.id.item_action).setOnClickListener { open(item) }
            v.setOnClickListener { open(item) }
            rows[item.key] = v
            container.addView(v)
        }
        refresh()
    }

    private fun refresh() {
        var on = 0
        val list = items()
        for (item in list) {
            val ok = granted(item)
            if (ok) on++
            val v = rows[item.key] ?: continue
            val state = v.findViewById<TextView>(R.id.item_state)
            val action = v.findViewById<TextView>(R.id.item_action)
            val bar = v.findViewById<View>(R.id.item_bar)

            state.text = if (ok) "已开启" else "未开启"
            state.setTextColor(getColor(if (ok) R.color.perm_ok else R.color.perm_warn))
            state.setBackgroundResource(if (ok) R.drawable.bg_pill_on else R.drawable.bg_pill_off)

            action.text = if (ok) "已开启" else "去开启"
            action.isEnabled = !ok
            action.isAlpha = if (ok) 0.45f else 1f
            action.setBackgroundResource(if (ok) R.drawable.bg_action_done else R.drawable.bg_action)
            action.setTextColor(getColor(if (ok) R.color.perm_sub else R.color.white))

            bar.setBackgroundColor(getColor(if (ok) R.color.perm_ok else R.color.perm_warn))
        }
        tvSum.text = getString(R.string.perm_sum, on, list.size)
    }

    // ---------------- 去要权限 ----------------

    private fun open(item: Item) {
        when (item.kind) {
            Kind.RUNTIME -> askRuntime(item.perms)

            Kind.LOCATION -> {
                if (!item.perms.all { granted(it) }) {
                    askRuntime(item.perms)
                } else {
                    // 权限给了但系统定位开关关着 → 直接跳定位设置
                    openPage(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            }

            Kind.ALL_FILES -> {
                // 先试「只针对本应用」的页面，没有这个页面的机型退回总列表
                val app = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                if (!tryOpen(app)) {
                    tryOpen(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }

            Kind.OVERLAY -> openPage(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )

            Kind.NOTIFICATION -> {
                if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                    askRuntime(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                } else {
                    openPage(notificationSettings())
                }
            }
        }
    }

    private fun askRuntime(perms: Array<String>) {
        if (Build.VERSION.SDK_INT < 23) return
        // 这就是系统自己的授权弹窗，不是自制对话框
        requestPermissions(perms, REQ_RUNTIME)
    }

    private fun notificationSettings(): Intent =
        if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }

    private fun tryOpen(intent: Intent): Boolean = try {
        startActivityForResult(intent, REQ_PAGE)
        true
    } catch (e: Exception) {
        false
    }

    private fun openPage(intent: Intent) {
        if (!tryOpen(intent)) {
            if (!tryOpen(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))) {
                toast("这台手机打不开对应的设置页，请手动到系统设置里开启")
            }
        }
    }

    // ---------------- 一键开启：一项一项弹 ----------------

    private fun startGuide() {
        chain.clear()
        for (item in items()) if (!granted(item)) chain.add(item.key)
        guiding = chain.isNotEmpty()
        if (!guiding) {
            if (allGranted()) enterMain() else refresh()
            return
        }
        next()
    }

    private fun next() {
        while (chain.isNotEmpty()) {
            val key = chain.removeAt(0)
            val item = items().firstOrNull { it.key == key } ?: continue
            if (!granted(item)) {
                open(item)          // 跳出去，等系统那边回来再继续
                return
            }
        }
        guiding = false
        refresh()
        if (allGranted()) {
            toast("都开好了，正在进入")
            enterMain()
        }
    }

    // ---------------- 从系统设置/授权弹窗回来 ----------------

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_RUNTIME) return
        refresh()
        if (guiding) {
            container.postDelayed({ next() }, 120)   // 稍等一下，让系统弹窗彻底收掉
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PAGE) return
        refresh()
        if (guiding) container.postDelayed({ next() }, 160)
    }

    override fun onResume() {
        super.onResume()
        if (::container.isInitialized && rows.isNotEmpty()) refresh()
    }

    // ---------------- 收尾 ----------------

    private fun enterMain() {
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
