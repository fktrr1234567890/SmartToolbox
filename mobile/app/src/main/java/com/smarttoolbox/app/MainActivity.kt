package com.smarttoolbox.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import com.smarttoolbox.app.net.Link
import com.smarttoolbox.app.page.BasePage
import com.smarttoolbox.app.page.DownloadPage
import com.smarttoolbox.app.page.HistoryPage
import com.smarttoolbox.app.page.HomePage
import com.smarttoolbox.app.page.LinkPage
import com.smarttoolbox.app.page.MinePage
import com.smarttoolbox.app.page.ToolsPage
import com.smarttoolbox.app.ui.FrostedBar
import com.smarttoolbox.app.ui.SideDrawer
import com.smarttoolbox.app.ui.UiTheme

/**
 * 主界面外壳：底部一条毛玻璃栏四个板块，只有首页能拉出侧边栏。
 * 首页点：功能面板 → 互联页；超级下载 → 下载页；音为有你 → 拉起那个应用。
 */
class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var bar: FrostedBar
    private lateinit var drawer: SideDrawer
    private lateinit var home: HomePage
    private val pages = ArrayList<View>()
    private var linkPage: LinkPage? = null
    private var dlPage: DownloadPage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this)
        root.setBackgroundColor(UiTheme.BG)

        content = FrameLayout(this)
        root.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        home = HomePage(this)
        pages.add(home)
        pages.addAll(listOf(ToolsPage(this), HistoryPage(this), MinePage(this)))

        val inset = UiTheme.dp(this, UiTheme.BAR_H) + 24f * resources.displayMetrics.density
        pages.forEach { p ->
            p.visibility = View.GONE
            when (p) {
                is HomePage -> p.onOpenDrawer = { drawer.open() }
                is BasePage -> p.onOpenDrawer = { drawer.open() }
            }
            content.addView(
                p,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            p.setPadding(0, 0, 0, inset.toInt())
        }

        home.onFeature = { feat -> openFeature(feat) }

        bar = FrostedBar(this)
        bar.contentSource = { content }
        val barParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            UiTheme.dp(this, UiTheme.BAR_H).toInt(),
            Gravity.BOTTOM
        )
        barParams.bottomMargin = UiTheme.dp(this, 10f).toInt()
        barParams.leftMargin = UiTheme.dp(this, 10f).toInt()
        barParams.rightMargin = UiTheme.dp(this, 10f).toInt()
        root.addView(bar, barParams)

        drawer = SideDrawer(this)
        root.addView(
            drawer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        bar.onSelect = { i -> select(i) }

        setContentView(root)
        select(0)

        Link.autoConnect(this)
    }

    private fun openFeature(feat: String) {
        when (feat) {
            "feat:download" -> openDownload()
            "feat:sound" -> openSound()
            else -> openPanel(0)
        }
    }

    private fun openPanel(tab: Int) {
        val lp = linkPage ?: LinkPage(this).also {
            linkPage = it
            root.addView(
                it,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        lp.show(tab)
    }

    private fun openDownload() {
        val dp = dlPage ?: DownloadPage(this).also {
            dlPage = it
            root.addView(
                it,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        dp.show()
    }

    /** 「音为有你」：装了就拉起应用，没装就打开它的仓库页 */
    private fun openSound() {
        val i = packageManager.getLaunchIntentForPackage("com.fky.soundforyou")
        if (i != null) {
            startActivity(i)
            return
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/fktrr1234567890/Sound-for-you-Mobile")
                )
            )
        } catch (e: Exception) {
            Toast.makeText(this, "没装「音为有你」，也没有能开网页的浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    private fun select(index: Int) {
        pages.forEachIndexed { i, p ->
            p.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        bar.selected = index
        home.refreshState()
        content.post { bar.refreshBackdrop() }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        linkPage?.handleActivityResult(requestCode, resultCode, data)
    }

    override fun onBackPressed() {
        val lp = linkPage
        if (lp != null && lp.visibility == View.VISIBLE) {
            lp.hide()
            return
        }
        val dp = dlPage
        if (dp != null && dp.visibility == View.VISIBLE) {
            dp.hide()
            return
        }
        if (::drawer.isInitialized && drawer.isOpened) {
            drawer.close()
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    override fun onDestroy() {
        linkPage?.onDestroy()
        super.onDestroy()
    }
}
