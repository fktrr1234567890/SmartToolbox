# -*- coding: utf-8 -*-
"""智能工具箱 · 电脑端入口示例

先播约 2 秒启动界面（应用图标 + 「让功能变为免费」），再把同一个窗口交给主界面。
换成你自己的功能页：只改 build_main_window 就行，启动页不用动。
"""

import tkinter as tk
import tkinter.font as tkfont

from splash import show_then

BG = "#0E1422"
TEXT = "#E9EDF4"


def _font(root, size):
    for fam in ("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC",
                "Source Han Sans SC", "Noto Sans CJK SC", "SimHei", "TkDefaultFont"):
        if fam in set(tkfont.families(root)):
            return (fam, size)
    return ("TkDefaultFont", size)


def build_main_window(root):
    """启动页结束后来到这里，root 就是主窗口，直接往里搭内容"""
    root.title("智能工具箱")
    root.geometry("760x520")
    root.configure(bg=BG)
    tk.Label(root, text="主界面（这里放你的功能）", fg=TEXT, bg=BG,
             font=_font(root, 16)).pack(expand=True)


if __name__ == "__main__":
    show_then(build_main_window, duration_ms=2000)
