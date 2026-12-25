package com.smarttoolbox.app.page

import android.content.Context

/** 板块四：我的。没有抽屉入口。 */
class MinePage(context: Context) : BasePage(
    context,
    title = "我的",
    subtitle = "设置、署名、外接组件，后面都放这一页",
    buttonCount = 3,
    withDrawer = false
)
