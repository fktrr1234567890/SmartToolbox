# -*- coding: utf-8 -*-
"""电脑端的一套颜色和尺寸，跟手机端 UiTheme.kt 一一对应，改色只改这里。"""

BG = "#0E1422"
BG_DEEP = "#0A0F1A"
CARD = "#16202F"
CARD_2 = "#1B2536"
STROKE = "#24304A"
TEXT = "#E9EDF4"
SUB = "#93A0B4"
MUTED = "#6B7A90"
ACCENT = "#C8332B"
ACCENT_SOFT = "#3A1C1C"     # 主题红的淡底（选中态），跟手机端 0x26C8332B 视觉一致
WARN = "#E0453A"

# 尺寸（dp，乘 density）
BAR_H = 78
BAR_RADIUS = 26
PAGE_PAD = 20
BTN_H = 92
BTN_RADIUS = 18
BTN_GAP = 12

BAR_MARGIN = 10

# 字体候选：优先中文字体，找不到就交给 PIL 的默认字体
FONT_CANDIDATES_BOLD = [
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
    "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
    "C:/Windows/Fonts/msyhbd.ttc",
    "C:/Windows/Fonts/msyh.ttc",
    "/System/Library/Fonts/PingFang.ttc",
]
FONT_CANDIDATES_REG = [
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
    "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
    "C:/Windows/Fonts/msyh.ttc",
    "/System/Library/Fonts/PingFang.ttc",
]
