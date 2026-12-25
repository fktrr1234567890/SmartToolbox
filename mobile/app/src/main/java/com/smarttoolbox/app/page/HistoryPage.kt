package com.smarttoolbox.app.page

import android.content.Context

/** 板块三：记录。没有抽屉入口。 */
class HistoryPage(context: Context) : BasePage(
    context,
    title = "记录",
    subtitle = "做过的每一件事都会按时间排在这里",
    buttonCount = 4,
    withDrawer = false
)
