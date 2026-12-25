# -*- coding: utf-8 -*-
"""智能工具箱 · 启动界面（约 2 秒）

进入应用先显示：深蓝底 + 应用图标卡片 + 下面一行字「让功能变为免费」，
停留约 2000ms 后自动进主界面。图标不是在贴图片，而是在画布上照矢量坐标现画的，
所以仓库里没有任何图片文件。

用法：
    from splash import show_then
    from main import build_main_window
    show_then(build_main_window, duration_ms=2000)
"""

import tkinter as tk
import tkinter.font as tkfont

# ---------------- 尺寸参数（460x540 的启动窗口，单位 px） ----------------
WIN_W = 460
WIN_H = 540
CARD = 268                    # 图标卡片边长
CARD_TOP = 96                 # 卡片顶点 y
TEXT_Y = 438                  # 那行字的基线位置（中心点）
TEXT_SIZE = 29                # 字号（pt）
SLOGAN = "让功能变为免费"
DURATION_MS = 2000            # 停留时长

# ---------------- 配色（与 icons/icon-source.svg 一致） ----------------
BG = "#0E1422"
CARD_TOP_C = "#2C3A54"
CARD_BOT_C = "#0E1422"
C_LID = "#E0453A"
C_LID_HI = "#F06A5D"
C_SEAM = "#701412"
C_BOX = "#C8332B"
C_BOX_DARK = "#7E1A16"
C_HANDLE = "#21242C"
C_CLASP = "#C6CCD6"
C_CLASP_HI = "#EEF2F8"
C_CLASP_SLOT = "#5A606C"
C_LATCH = "#D7DCE4"
C_LATCH_HI = "#ECF0F5"
C_KEYHOLE = "#3A3E46"
C_FOOT = "#262830"
TEXT_C = "#E9EDF4"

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
        inset = 0.0
        if dy < radius:
            k = 1.0 - dy / radius
            inset = radius - (radius ** 2 - (radius * k) ** 2) ** 0.5
        cv.create_line(x0 + inset, y, x1 - inset, y, fill=color, width=2)


def _rrect(cv, box, radius, fill, outline=""):
    """圆角矩形：两矩形 + 四圆拼（Canvas 没有圆角矩形）"""
    x0, y0, x1, y1 = box
    r = min(radius, (x1 - x0) / 2, (y1 - y0) / 2)
    if r <= 0:
        return cv.create_rectangle(x0, y0, x1, y1, fill=fill, outline=outline or fill)
    cv.create_rectangle(x0 + r, y0, x1 - r, y1, fill=fill, outline=fill)
    cv.create_rectangle(x0, y0 + r, x1, y1 - r, fill=fill, outline=fill)
    for cx, cy in ((x0 + r, y0 + r), (x1 - r, y0 + r), (x0 + r, y1 - r), (x1 - r, y1 - r)):
        cv.create_oval(cx - r, cy - r, cx + r, cy + r, fill=fill, outline=fill)
    if outline:
        cv.create_line(x0 + r, y0, x1 - r, y0, fill=outline, width=2)
        cv.create_line(x0 + r, y1, x1 - r, y1, fill=outline, width=2)


def _draw_icon(cv, cx, cy, side):
    """按 icons/icon-source.svg 的 1024 坐标，把工具箱画到卡片中心"""
    s = side / 1024.0

    def X(v):
        return cx + (v - 512) * s

    def Y(v):
        return cy + (v - 512) * s

    # 卡片
    half = side / 2
    _gradient_card(cv, cx - half, cy - half, cx + half, cy + half, 225 * s)

    # 提手：一段圆弧 + 两条腿
    cv.create_arc(X(374), Y(300), X(650), Y(524), start=0, extent=180,
                  style="arc", outline=C_HANDLE, width=max(2, int(36 * s)))
    for lx in (374, 650):
        cv.create_line(X(lx), Y(412), X(lx), Y(492), fill=C_HANDLE,
                       width=max(2, int(36 * s)), capstyle="round")

    # 箱盖 + 顶亮条 + 分缝
    _rrect(cv, (X(240), Y(470), X(784), Y(588)), 20 * s, C_LID, C_SEAM)
    _rrect(cv, (X(262), Y(482), X(762), Y(496)), 7 * s, C_LID_HI)
    cv.create_rectangle(X(240), Y(580), X(784), Y(592), fill=C_SEAM, outline=C_SEAM)

    # 箱身 + 底部暗边
    _rrect(cv, (X(266), Y(572), X(758), Y(778)), 20 * s, C_BOX, C_SEAM)
    _rrect(cv, (X(266), Y(748), X(758), Y(778)), 16 * s, C_BOX_DARK)

    # 两侧扣具
    for lx in (300, 724):
        _rrect(cv, (X(lx - 23), Y(500), X(lx + 23), Y(600)), 8 * s, C_CLASP)
        _rrect(cv, (X(lx - 20), Y(504), X(lx + 20), Y(516)), 5 * s, C_CLASP_HI)
        cv.create_rectangle(X(lx - 11), Y(548), X(lx + 11), Y(566),
                            fill=C_CLASP_SLOT, outline=C_CLASP_SLOT)

    # 中央锁扣 + 锁眼
    _rrect(cv, (X(464), Y(540), X(560), Y(622)), 12 * s, C_LATCH)
    _rrect(cv, (X(468), Y(544), X(556), Y(556)), 6 * s, C_LATCH_HI)
    r = 15 * s
    cv.create_oval(X(512) - r, Y(581) - r, X(512) + r, Y(581) + r,
                   fill=C_KEYHOLE, outline=C_KEYHOLE)
    cv.create_polygon(X(505), Y(588), X(519), Y(588), X(524), Y(604), X(500), Y(604),
                      fill=C_KEYHOLE, outline=C_KEYHOLE)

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
        root.attributes("-alpha", 0.0)           # 透明起步，下面淡入
    except tk.TclError:
        pass
    if center:
        sw, sh = root.winfo_screenwidth(), root.winfo_screenheight()
        root.geometry("%dx%d+%d+%d" % (WIN_W, WIN_H,
                                       (sw - WIN_W) // 2, (sh - WIN_H) // 2))
    else:
        root.geometry("%dx%d+0+0" % (WIN_W, WIN_H))
    try:
        root.attributes("-topmost", True)
    except tk.TclError:
        pass

    cv = tk.Canvas(root, width=WIN_W, height=WIN_H, bg=BG, highlightthickness=0)
    cv.pack()

    side = CARD
    _draw_icon(cv, WIN_W / 2, CARD_TOP + side / 2, side)

    if draw_text:
        cv.create_text(WIN_W / 2, TEXT_Y, text=SLOGAN, fill=TEXT_C,
                       font=(_font_family(root), TEXT_SIZE, "bold"), anchor="center")
    root.update_idletasks()
    return cv


def _fade_in(root, steps=12, delay=16):
    """淡入：alpha 从 0 到 1，小步走，共 ~0.2 秒"""
    def step(i=0):
        try:
            root.attributes("-alpha", min(1.0, i / steps))
        except tk.TclError:
            return
        if i < steps:
            root.after(delay, lambda: step(i + 1))
    step()


def show_then(on_done, duration_ms=DURATION_MS, fade=True):
    """先播启动界面，到点后把根窗口交给 on_done(root)。

    启动界面是个无边框 Toplevel（到点就销毁），根窗口全程隐藏但一直活着，
    这样不会出现双窗口，也不会因为反复开关窗口边框而闪一下。
    """
    root = tk.Tk()
    root.withdraw()                             # 根窗口先藏着
    splash = tk.Toplevel(root)
    splash.transient(root)
    _build(splash, draw_text=True)
    if fade:
        _fade_in(splash)
    else:
        try:
            splash.attributes("-alpha", 1.0)
        except tk.TclError:
            pass

    def finish():
        splash.destroy()                        # 先掀启动层
        root.deiconify()                         # 再露主窗口
        on_done(root)                            # 在同一个根窗口里搭主界面

    root.after(duration_ms, finish)
    root.mainloop()


if __name__ == "__main__":
    def _demo(root):
        root.title("智能工具箱")
        root.geometry("760x520")
    show_then(_demo)
