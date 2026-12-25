# -*- coding: utf-8 -*-
"""智能工具箱 · 电脑端权限页

进来先扫一遍五项权限（存储 / 位置信息 / 麦克风 / 悬浮窗 / 消息），缺哪项就点哪项——
点下去是直接打开 Windows 自己的那个设置开关页（ms-settings:xxx），不是自制弹窗。
从系统设置回来窗口重新拿到焦点时会自动重扫，状态跟着变。

Windows 上的状态来源：HKCU\\...\\CapabilityAccessManager\\ConsentStore 下的
location / microphone，以及 PushNotifications 的 ToastEnabled。
非 Windows 系统只做展示，不假装能改系统权限。
"""

import os
import subprocess
import sys
import tkinter as tk

from splash import pick_font_family

BG = "#0E1422"
ROW = "#16202F"
STROKE = "#24304A"
TEXT = "#E9EDF4"
SUB = "#93A0B4"
C_OK = "#3FBF7F"
C_WARN = "#E0453A"
C_UNK = "#E0A83A"
C_NA = "#6B7A90"
ACCENT = "#C8332B"

IS_WIN = sys.platform.startswith("win")

# 状态 → 药丸底色（底色调淡，跟状态色同一色相）
PILL_BG = {
    "ok": "#17301F",
    "deny": "#331B1A",
    "unknown": "#33280F",
    "na": "#1E2633",
}

STATE_TEXT = {
    "ok": ("已开启", C_OK),
    "deny": ("未开启", C_WARN),
    "unknown": ("需确认", C_UNK),
    "na": ("无需授权", C_NA),
}


class Perm(object):
    def __init__(self, key, title, desc, state, uri=None):
        self.key = key
        self.title = title
        self.desc = desc
        self.state = state
        self.uri = uri

    @property
    def text_color(self):
        return STATE_TEXT.get(self.state, ("未知", SUB))[1]

    @property
    def text(self):
        return STATE_TEXT.get(self.state, ("未知", SUB))[0]


# ---------------- 扫权限 ----------------
def _reg(path, name="Value"):
    """读 HKCU 下的一个值，读不到返回 None"""
    if not IS_WIN:
        return None
    import winreg
    try:
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, path) as k:
            value, _ = winreg.QueryValueEx(k, name)
            return value
    except OSError:
        return None


def _consent(app):
    path = ("Software\\Microsoft\\Windows\\CurrentVersion\\"
            "CapabilityAccessManager\\ConsentStore\\" + app)
    value = _reg(path)
    if value is None:
        return "unknown"
    return "ok" if str(value).lower() == "allow" else "deny"


def _toast():
    value = _reg("Software\\Microsoft\\Windows\\CurrentVersion\\PushNotifications", "ToastEnabled")
    if value is None:
        return "unknown"
    try:
        return "ok" if int(value) != 0 else "deny"
    except (TypeError, ValueError):
        return "unknown"


def scan():
    """扫一遍，返回五项权限的当前状态"""
    if IS_WIN:
        return [
            Perm("storage", "存储", "直接读写你的用户目录，无系统级开关", "na"),
            Perm("location", "位置信息", "附近工具、局域网设备发现、天气",
                 _consent("location"), "ms-settings:privacy-location"),
            Perm("mic", "麦克风", "录音、语音输入、音频工具",
                 _consent("microphone"), "ms-settings:privacy-microphone"),
            Perm("overlay", "悬浮窗", "窗口置顶由程序控制，无需系统授权", "na"),
            Perm("notify", "消息", "处理进度与完成提醒，不发广告",
                 _toast(), "ms-settings:notifications"),
        ]
    # 非 Windows：只做展示，不假装能改系统权限
    return [
        Perm("storage", "存储", "电脑端直接读写用户目录，无系统级开关", "na"),
        Perm("location", "位置信息", "附近工具、局域网设备发现、天气", "unknown"),
        Perm("mic", "麦克风", "录音、语音输入、音频工具", "unknown"),
        Perm("overlay", "悬浮窗", "窗口置顶由程序控制，无需系统授权", "na"),
        Perm("notify", "消息", "处理进度与完成提醒，不发广告", "unknown"),
    ]


def open_settings(uri):
    """打开系统自己的设置页，成功返回 True"""
    if not uri:
        return False
    try:
        if IS_WIN:
            os.startfile(uri)             # ms-settings: 交给系统自己打开
            return True
        if sys.platform == "darwin":
            subprocess.Popen(["open", uri])
            return True
    except Exception:
        return False
    return False


# ---------------- 画界面 ----------------
def _rr(cv, box, r, fill, outline=None, width=1):
    """圆角矩形（Canvas 没有现成的圆角矩形）"""
    x0, y0, x1, y1 = box
    cv.create_rectangle(x0 + r, y0, x1 - r, y1, fill=fill, outline="")
    cv.create_rectangle(x0, y0 + r, x1, y1 - r, fill=fill, outline="")
    for cx, cy in ((x0 + r, y0 + r), (x1 - r, y0 + r), (x0 + r, y1 - r), (x1 - r, y1 - r)):
        cv.create_oval(cx - r, cy - r, cx + r, cy + r, fill=fill, outline="")
    if outline:
        cv.create_line(x0 + r, y0, x1 - r, y0, fill=outline, width=width)
        cv.create_line(x0 + r, y1, x1 - r, y1, fill=outline, width=width)
        cv.create_line(x0, y0 + r, x0, y1 - r, fill=outline, width=width)
        cv.create_line(x1, y0 + r, x1, y1 - r, fill=outline, width=width)
        cv.create_arc(x0, y0, x0 + 2 * r, y0 + 2 * r, start=90, extent=90,
                      style="arc", outline=outline, width=width)
        cv.create_arc(x1 - 2 * r, y0, x1, y0 + 2 * r, start=0, extent=90,
                      style="arc", outline=outline, width=width)
        cv.create_arc(x0, y1 - 2 * r, x0 + 2 * r, y1, start=180, extent=90,
                      style="arc", outline=outline, width=width)
        cv.create_arc(x1 - 2 * r, y1 - 2 * r, x1, y1, start=270, extent=90,
                      style="arc", outline=outline, width=width)


class PermissionPage(object):
    """权限页；root 是那个一直活着的 Tk 根窗口"""

    W, H = 700, 686

    def __init__(self, root, on_done):
        self.root = root
        self.on_done = on_done
        self.hits = []
        self.hint = ""

        root.title("智能工具箱 · 权限")
        root.geometry("%dx%d" % (self.W, self.H))
        root.configure(bg=BG)
        self.cv = tk.Canvas(root, width=self.W, height=self.H, bg=BG,
                            highlightthickness=0, bd=0)
        self.cv.pack(fill="both", expand=True)
        self.cv.bind("<Button-1>", self._on_click)
        self._focus_id = root.bind("<FocusIn>", self._on_focus)   # 从系统设置回来重扫

        self.items = scan()
        self.draw()

    def _on_focus(self, _event=None):
        if self.cv.winfo_exists():
            self.draw()

    def enter(self):
        """交棒给主界面：先把权限页拆干净，别留残影"""
        try:
            self.root.unbind("<FocusIn>", self._focus_id)
        except tk.TclError:
            pass
        self.cv.destroy()
        self.on_done(self.root)

    # ---------- 绘制 ----------
    def draw(self):
        cv = self.cv
        cv.delete("all")
        self.hits = []

        fam = pick_font_family(self.root, 16)
        f_title = (fam, 23, "bold")
        f_sum = (fam, 12)
        f_intro = (fam, 12)
        f_row = (fam, 15, "bold")
        f_desc = (fam, 12)
        f_pill = (fam, 12, "bold")
        f_action = (fam, 13, "bold")
        f_primary = (fam, 15, "bold")

        self.items = scan()
        ok = len([p for p in self.items if p.state == "ok"])
        na = len([p for p in self.items if p.state == "na"])
        summary = "已开启 %d/%d" % (ok + na, len(self.items))
        if na:
            summary += "（%d 项无需授权）" % na

        cv.create_text(26, 42, text="开启权限", anchor="w", fill=TEXT, font=f_title)
        cv.create_text(26, 76, text=summary, anchor="w", fill=SUB, font=f_sum)
        cv.create_text(26, 104, anchor="w", fill=SUB, font=f_intro,
                       text="缺哪项就点哪项，会直接打开系统自己的设置开关页，不是自制弹窗。")
        cv.create_text(26, 126, anchor="w", fill=SUB, font=f_intro,
                       text="从系统设置回来这里会自动重扫；跳过也能进，功能会受限。")

        y = 154
        for p in self.items:
            self._row(p, y, f_row, f_desc, f_pill, f_action)
            y += 78

        # 一键 / 进入
        self._btn((26, 550, 674, 596), ACCENT, None, "一键开启（逐个跳系统设置）",
                  f_primary, lambda: self._open_first_missing())
        self._btn((26, 604, 674, 646), "#1B2536", STROKE, "进入智能工具箱",
                  (fam, 14), self.enter)
        cv.create_text(350, 664, text=self.hint or "这些项都能跳过，随时回来再开",
                       fill=C_UNK if self.hint else SUB, font=f_desc)

        self.root.update_idletasks()   # 立刻刷出来，别等下一帧（避免刚露脸时是空的）

    def _row(self, p, y, f_row, f_desc, f_pill, f_action):
        cv = self.cv
        _rr(cv, (26, y, 674, y + 70), 16, ROW, STROKE)
        cv.create_rectangle(40, y + 15, 44, y + 55, fill=p.text_color, outline="")
        cv.create_text(58, y + 24, text=p.title, anchor="w", fill=TEXT, font=f_row)
        cv.create_text(58, y + 50, text=p.desc, anchor="w", width=360, fill=SUB, font=f_desc)

        # 状态药丸（底色调淡一点，跟状态色一致）
        _rr(cv, (444, y + 13, 536, y + 45), 15, PILL_BG.get(p.state, "#1E2633"))
        cv.create_text(490, y + 29, text=p.text, fill=p.text_color, font=f_pill)

        # 右侧按钮
        if p.state in ("na", "ok"):
            cv.create_text(600, y + 29, text="—" if p.state == "na" else "已开启",
                           fill=C_NA, font=f_action)
            return
        self._btn((536, y + 17, 664, y + 53), ACCENT, None, "去设置",
                  f_action, lambda p=p: self._open(p))

    def _btn(self, box, fill, outline, text, font, cmd):
        x0, y0, x1, y1 = box
        _rr(self.cv, box, 13, fill, outline)
        self.cv.create_text((x0 + x1) / 2, (y0 + y1) / 2, text=text,
                            fill=TEXT, font=font)
        self.hits.append((x0, y0, x1, y1, cmd))

    # ---------- 交互 ----------
    def _on_click(self, event):
        for x0, y0, x1, y1, cmd in reversed(self.hits):
            if x0 <= event.x <= x1 and y0 <= event.y <= y1:
                cmd()
                return

    def _open(self, p):
        if open_settings(p.uri):
            self.hint = "已打开系统设置，开完回来这里状态会变。"
        else:
            self.hint = ("这台系统没有对应的设置页，请手动到系统设置里开启" if not IS_WIN
                         else "打不开系统设置，请手动到设置里开启")
        self.draw()

    def _open_first_missing(self):
        for p in self.items:
            if p.state in ("deny", "unknown") and p.uri:
                self._open(p)
                return
        self.hint = "这些项都需要在系统设置里确认，请手动查看。"
        self.draw()


def gate(root, on_done):
    """先扫一遍：都齐了直接进主界面，有缺的才出权限页"""
    items = scan()
    if not [p for p in items if p.state in ("deny", "unknown")]:
        on_done(root)
        return None
    return PermissionPage(root, on_done)
