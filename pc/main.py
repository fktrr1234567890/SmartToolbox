# -*- coding: utf-8 -*-
"""智能工具箱 · 电脑端入口示例

先播约 2 秒启动界面（应用图标 + 「让功能变为免费」），再把同一个窗口交给主界面。
换成你自己的功能页：只改 build_main_window 就行，启动页不用动。
"""

import tkinter as tk

from splash import show_then, pick_font_family

BG = "#0E1422"
TEXT = "#E9EDF4"


def _font(root, size):
    return (pick_font_family(root, size), size)


def build_main_window(root):
    """启动页结束后来这里，root 就是同一个窗口，直接往里搭内容"""
    root.title("智能工具箱")
    root.geometry("760x520")
    root.configure(bg=BG)
    w, h = 760, 520
    cv = tk.Canvas(root, width=w, height=h, bg=BG, highlightthickness=0)
    cv.pack(fill="both", expand=True)
    cv.create_text(w // 2, h // 2, text="主界面（这里放你的功能）",
                   fill=TEXT, font=_font(root, 16))


if __name__ == "__main__":
    show_then(build_main_window, duration_ms=2000)
