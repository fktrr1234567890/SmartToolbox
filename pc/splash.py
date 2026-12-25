# -*- coding: utf-8 -*-
"""智能工具箱 · 启动界面（电脑端）

进入应用先显示约 2 秒：应用图标（深蓝圆角卡片 + 红色工具箱）+ 下面一行字
「让功能变为免费」。整块图形都用 tkinter 画布按矢量坐标画出来，不读图片文件。

用法（见 main.py）：

    from splash import show_then
    show_then(build_main_window, duration_ms=2000)
"""

import math
import tkinter as tk
import tkinter.font as tkfont

# ---------------- 版式 ----------------
WIN_W, WIN_H = 460, 540      # 启动窗口尺寸
CARD = 268                   # 图标卡片边长
CARD_TOP = 96                # 卡片距顶
TEXT_Y = 438                 # 那行字的位置
TEXT_SIZE = 29               # 字号（pt）
SLOGAN = "让功能变为免费"

# ---------------- 配色（同 icons/icon-source.svg） ----------------
BG = "#0E1422"
CARD_TOP_C = (44, 58, 84)    # 卡片渐变上
CARD_BOT_C = (14, 20, 34)    # 卡片渐变下
TEXT_COLOR = "#E9EDF4"

C_HANDLE = "#21242C"
C_BODY = "#C8332B"
C_BODY_DARK = "#7E1A16"
C_LID = "#E0453A"
C_LID_STRIP = "#F79B8A"
C_SEAM = "#701412"
C_BUCKLE = "#C6CCD6"
C_BUCKLE_HI = "#EEF2F8"
C_BUCKLE_SLOT = "#5A606C"
C_LATCH = "#D7DCE4"
C_LATCH_HI = "#ECF0F5"
C_KEYHOLE = "#3A3E46"
C_FOOT = "#262830"

FONT_STACK = ("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
              "Source Han Sans SC", "Noto Sans CJK SC", "Noto Sans CJK JP",
              "WenQuanYi Micro Hei", "WenQuanYi Zen Hei", "SimHei",
              "Hiragino Sans GB", "Songti SC", "song")


# ---------------- 基础绘制 ----------------
def _mix(a, b, t):
    return "#%02x%02x%02x" % tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def _gradient_card(cv, x0, y0, x1, y1, radius):
    """竖直渐变的圆角卡片（tkinter 没有渐变，用逐行细线拼）"""
    for y in range(int(y0), int(y1) + 1):
        t = (y - y0) / max(1, (y1 - y0))
        color = _mix(CARD_TOP_C, CARD_BOT_C, t)
        dy = min(y - y0, y1 - y)
        if dy < radius:
            dx = radius - math.sqrt(max(0.0, radius * radius - (radius - dy) ** 2))
        else:
            dx = 0.0
        cv.create_line(x0 + dx, y + 0.5, x1 - dx, y + 0.5, fill=color)


def _rrect(cv, box, r, fill):
    """圆角矩形：两块矩形 + 四个圆角"""
    x0, y0, x1, y1 = box
    r = max(0.0, min(r, (x1 - x0) / 2, (y1 - y0) / 2))
    cv.create_rectangle(x0 + r, y0, x1 - r, y1, fill=fill, outline="")
    cv.create_rectangle(x0, y0 + r, x1, y1 - r, fill=fill, outline="")
    for cx, cy in ((x0 + r, y0 + r), (x1 - r, y0 + r), (x0 + r, y1 - r), (x1 - r, y1 - r)):
        cv.create_oval(cx - r, cy - r, cx + r, cy + r, fill=fill, outline="")


def draw_icon(cv, card_x0, card_y0, card_size):
    """画图标：深蓝圆角卡片 + 里面的红色铁皮工具箱（坐标与矢量图标一致）"""
    s = card_size / 944.0          # 图标 1024 视口里卡片占 944
    radius = 225 * s

    _gradient_card(cv, card_x0, card_y0, card_x0 + card_size, card_y0 + card_size, radius)

    def X(x):  # noqa: N802
        return card_x0 + (x - 40) * s

    def Y(y):  # noqa: N802
        return card_y0 + (y - 40) * s

    w = 36 * s

    # 提手（半圆弧 + 两条腿，压在箱体后面）
    cv.create_arc(X(374), Y(300), X(650), Y(524), start=0, extent=180, style="arc",
                  outline=C_HANDLE, width=w)
    for leg_x in (374, 650):
        cv.create_line(X(leg_x), Y(412), X(leg_x), Y(492),
                       fill=C_HANDLE, width=w, capstyle="round")

    # 箱身 + 底部暗边
    _rrect(cv, (X(266), Y(572), X(758), Y(778)), 20 * s, C_BODY)
    _rrect(cv, (X(266), Y(748), X(758), Y(778)), 16 * s, C_BODY_DARK)

    # 箱盖 + 盖顶亮条 + 分缝
    _rrect(cv, (X(240), Y(470), X(784), Y(588)), 20 * s, C_LID)
    cv.create_rectangle(X(262), Y(482), X(762), Y(496), fill=C_LID_STRIP, outline="")
    cv.create_rectangle(X(240), Y(580), X(784), Y(592), fill=C_SEAM, outline="")

    # 两侧扣具
    for cx in (300, 724):
        _rrect(cv, (X(cx - 23), Y(552), X(cx + 23), Y(604)), 8 * s, C_BUCKLE)
        cv.create_rectangle(X(cx - 23), Y(552), X(cx + 23), Y(568),
                            fill=C_BUCKLE_HI, outline="")
        cv.create_rectangle(X(cx - 13), Y(572), X(cx + 13), Y(584),
                            fill=C_BUCKLE_SLOT, outline="")

    # 中央锁扣 + 锁眼
    _rrect(cv, (X(464), Y(540), X(560), Y(622)), 12 * s, C_LATCH)
    cv.create_rectangle(X(464), Y(540), X(560), Y(566), fill=C_LATCH_HI, outline="")
    cv.create_oval(X(497), Y(566), X(527), Y(596), fill=C_KEYHOLE, outline="")
    cv.create_polygon(X(505), Y(588), X(519), Y(588), X(523), Y(610), X(501), Y(610),
                      fill=C_KEYHOLE, outline="")

    # 箱脚
    _rrect(cv, (X(292), Y(772), X(372), Y(792)), 8 * s, C_FOOT)
    _rrect(cv, (X(652), Y(772), X(732), Y(792)), 8 * s, C_FOOT)


def pick_font_family(root, size=TEXT_SIZE):
    """挑一个真存在、并且会尊重字号的字体族。

    坑：像 'fixed' 这种位图族会直接无视字号（写 29 也只给 9pt），
    所以候选字体要实测一遍 actual('size')，不对就换下一个。
    """
    available = sorted(set(tkfont.families(root)))
    for family in FONT_STACK:                 # 先按偏好顺序找
        if family in available:
            return family
    for family in available:                  # 再退而求其次：能按字号来的就行
        try:
            probe = tkfont.Font(root=root, family=family, size=size)
            honored = probe.actual("size") == size
            probe.delete_font()
            if honored:
                return family
        except tk.TclError:
            continue
    return tkfont.nametofont("TkDefaultFont").actual("family")


_font_family = pick_font_family              # 老名字留着，别处还在用


def _build(root, draw_text=True, center=True):
    root.overrideredirect(True)                  # 无边框
    root.configure(bg=BG)
    try:
        root.attributes("-topmost", True)
    except tk.TclError:
        pass
    if center:
        sw, sh = root.winfo_screenwidth(), root.winfo_screenheight()
        root.geometry("%dx%d+%d+%d" % (WIN_W, WIN_H, (sw - WIN_W) // 2, (sh - WIN_H) // 2))
    else:
        root.geometry("%dx%d+0+0" % (WIN_W, WIN_H))

    cv = tk.Canvas(root, width=WIN_W, height=WIN_H, bg=BG, highlightthickness=0, bd=0)
    cv.pack(fill="both", expand=True)

    draw_icon(cv, (WIN_W - CARD) / 2, CARD_TOP, CARD)
    if draw_text:
        cv.create_text(WIN_W / 2, TEXT_Y, text=SLOGAN, fill=TEXT_COLOR,
                       font=(_font_family(root), TEXT_SIZE, "bold"), anchor="center")
    return cv


def _fade_in(root, steps=12, interval=18, start=0.0, end=1.0):
    """0.2 秒左右的淡入，避免生硬弹出；平台不支持就跳过"""
    try:
        root.attributes("-alpha", start)
    except tk.TclError:
        return

    def step(i):
        try:
            if i > steps:
                root.attributes("-alpha", end)
                return
            root.attributes("-alpha", start + (end - start) * i / steps)
        except tk.TclError:
            return
        root.after(interval, step, i + 1)

    step(0)


def _switch_to_main(root, on_done):
    """主窗口：根窗口全程隐藏，这里直接把它显示出来交给主界面"""
    if on_done is None:
        root.destroy()
        return
    root.deiconify()
    on_done(root)                          # 主界面直接往这个 root 里搭


def show_then(on_done=None, duration_ms=2000, fade=True):
    """显示启动界面 duration_ms 毫秒，然后收掉，把 Tk 根窗口交给 on_done(root)

    启动界面是个无边框 Toplevel（到点就销毁），根窗口全程隐藏但一直活着，
    这样不会出现双窗口、也不会因为反复开关窗口边框而闪一下。
    """
    root = tk.Tk()
    root.title("智能工具箱")
    root.withdraw()

    splash = tk.Toplevel(root)
    splash.title("智能工具箱")
    _build(splash)
    if fade:
        _fade_in(splash)

    def finish():
        try:
            splash.destroy()
        except tk.TclError:
            pass
        _switch_to_main(root, on_done)

    root.after(int(duration_ms), finish)
    root.mainloop()


if __name__ == "__main__":
    show_then()
