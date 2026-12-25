package com.smarttoolbox.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.smarttoolbox.app.net.Link
import com.smarttoolbox.app.page.BasePage
import com.smarttoolbox.app.page.HistoryPage
import com.smarttoolbox.app.page.HomePage
import com.smarttoolbox.app.page.LinkPage
import com.smarttoolbox.app.page.MinePage
import com.smarttoolbox.app.page.ToolsPage
import com.smarttoolbox.app.ui.FrostedBar
import com.smarttoolbox.app.ui.SideDrawer
import com.smarttoolbox.app.ui.UiTheme

/**
 * 主界面外壳：底下一条毛玻璃栅放四个板块，第一个板块能从左上角拉出侧边栅。
 * 页面本身在 page/ 里各画各的；这里只负责搭壳、切板块、开合抽屉，
 * 以及把首页点进来的「PC 与手机 互联」盖在最上面。
 */
class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var bar: FrostedBar
    private lateinit var drawer: SideDrawer
    private lateinit var home: HomePage
    private val pages = ArrayList<View>()
    private var linkPage: LinkPage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this)
        root.setBackgroundColor(UiTheme.BG)

        // 内容铺满整屏，底部栅浮在上面，这样毛玻璃能糊到真内容
        content = FrameLayout(this)
        root.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        home = HomePage(this)
        val others: List<View> = listOf(ToolsPage(this), HistoryPage(this), MinePage(this))
        pages.add(home)
        pages.addAll(others)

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
            // 别让按钮被底部栅压住
            p.setPadding(0, 0, 0, inset.toInt())
        }

        // 首页六个入口：点哪个就把互联面板翻到对应那一页
        home.onFeature = { feat -> openLink(feat) }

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

        // 抽屉（只有首页会调 open，其他板块没有入口）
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

        // 上次绑过电脑的话，进来自动接一下，接不上也不吵
        Link.autoConnect(this)
    }

    /** 首页的 feat:xxx 打开互联面板，映射跟电脑端 FEATURE_TABS 一致 */
    private fun openLink(feat: String) {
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
        val tab = when (feat) {
            "feat:pair" -> 0
            "feat:transfer", "feat:conv" -> 1
            "feat:screen" -> 2
            "feat:remote" -> 3
            else -> 0
        }
        lp.show(tab)
    }

    private fun select(index: Int) {
        pages.forEachIndexed { i, p ->
            p.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        bar.selected = index
        home.refreshState()
        // 换页之后内容变了，重新截一张给毛玻璃用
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
