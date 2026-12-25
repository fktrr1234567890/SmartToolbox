package com.smarttoolbox.app.page

import android.content.Context

/** 板块一：首页。只有这个板块有左上角的抽屉入口。 */
class HomePage(context: Context) : BasePage(
    context,
    title = "首页",
    subtitle = "智能工具箱 · 让功能变为免费",
    buttonCount = 4,
    withDrawer = true
) {
    override fun hint(): String = "左上角三道杠可以拉出侧边栏"
}
