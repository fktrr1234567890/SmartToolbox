package com.smarttoolbox.app.page

import android.content.Context

/** 板块二：工具。六个占位按钮，没有抽屉入口。 */
class ToolsPage(context: Context) : BasePage(
    context,
    title = "工具",
    subtitle = "文件整理、转换、提取……都会放在这里",
    buttonCount = 6,
    withDrawer = false
)
