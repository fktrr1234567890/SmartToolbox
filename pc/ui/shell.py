# -*- coding: utf-8 -*-
"""电脑端主界面外壳：四个板块 + 底部毛玻璃栏 + 左侧抽屉。

界面是 render.py 用 PIL 画好的整图，这里只负责把图贴到 Canvas 上、处理点击、切板块。
跟手机端 MainActivity 的分工一样：壳子管切换，页面自己画自己。
"""

import tkinter as tk

import base64
import io
import os
import subprocess
import sys
import webbrowser

from . import render
from . import theme as T
from .link_panel import LinkPanel

# 首页只有一张「功能面板」卡 → 打开面板的第一个页签（里面再切）
FEATURE_TABS = {
    "feat:panel": 0,
}

# 「音为有你」两边仓库（电脑端 / 手机端）
SOUND_PC = "https://github.com/fktrr1234567890/Sound-for-you-PC"
SOUND_MOBILE = "https://github.com/fktrr1234567890/Sound-for-you-Mobile"

WIDTH = 860
HEIGHT = 700
DENSITY = 1.4          # 1.4 倍：860px 宽约等于 614dp


class Shell(object):
    def __init__(self, root, page_index=0):
        self.root = root
        self.page = page_index
        self.drawer_open = False
        self.drawer_shift = 0.0
        self.hits = []
        self._photo = None
        self._link = None
        self.store_dir = os.path.join(os.path.expanduser("~"), "SmartToolbox", "received")

        root.title("智能工具箱")
        root.geometry("%dx%d" % (WIDTH, HEIGHT))
        root.configure(bg=T.BG)
        root.minsize(640, 560)

        self.cv = tk.Canvas(root, width=WIDTH, height=HEIGHT, bg=T.BG,
                            highlightthickness=0, bd=0)
        self.cv.pack(fill="both", expand=True)
        self.cv.bind("<Button-1>", self._on_click)
        root.bind("<Configure>", self._on_resize)
        root.bind("<Escape>", lambda e: self.close_drawer())

        self.redraw()

    # ---------- 画 ----------
    def redraw(self):
        w = max(self.cv.winfo_width(), 320)
        h = max(self.cv.winfo_height(), 400)
        img, self.hits = render.render(
            w, h, DENSITY, self.page,
            drawer_open=self.drawer_open, drawer_shift=self.drawer_shift
        )
        # 直接给 Tk 一张 base64 的 PNG：不依赖 PIL 的 ImageTk（部分环境里它是坏的）
        buf = io.BytesIO()
        img.save(buf, format="PNG")
        self._photo = tk.PhotoImage(data=base64.b64encode(buf.getvalue()).decode())
        self.cv.delete("all")
        self.cv.create_image(0, 0, image=self._photo, anchor="nw")

    def _on_resize(self, event):
        if event.widget is not self.root:
            return
        if getattr(self, "_resize_job", None):
            self.root.after_cancel(self._resize_job)
        self._resize_job = self.root.after(120, self.redraw)

    # ---------- 点 ----------
    def _on_click(self, event):
        x, y = event.x, event.y
        for name, box in reversed(self.hits):
            if box[0] <= x <= box[2] and box[1] <= y <= box[3]:
                self._act(name)
                return

    def _act(self, name):
        if name == "drawer":
            self.open_drawer()
        elif name.startswith("tab"):
            self.page = int(name[3:])
            self.drawer_open = False
            self.drawer_shift = 0.0
            self.redraw()
        elif name == "row:sound":
            self.close_drawer()
            self.open_sound()
        elif name.startswith("row"):
            self.close_drawer()      # 抽屉条目：都还是占位，点了就收起来
        elif name.startswith("feat:"):
            self._open_feature(name)
        elif name == "btn":
            self._flash()            # 占位按钮：点一下只闪一下

    def _open_feature(self, name):
        tab = FEATURE_TABS.get(name, 0)
        if self._link is not None and self._link.winfo_exists():
            self._link.switch(tab)
            self._link.lift()
            return
        self._link = LinkPanel(self.root, self.store_dir, start_tab=tab)

    # ---------- 音为有你 ----------
    def open_sound(self):
        """电脑上装的是 Sound for you 就用它打开，没装就开仓库页"""
        for exe in ("SoundForYou.exe", "SoundForYou", "sound-for-you"):
            try:
                subprocess.Popen([exe], cwd=os.path.expanduser("~"))
                return
            except Exception:
                pass
        url = SOUND_PC if sys.platform.startswith("win") else SOUND_MOBILE
        try:
            webbrowser.open(url)
        except Exception:
            pass

    def _flash(self):
        self.cv.create_rectangle(0, 0, WIDTH, HEIGHT, outline="#C8332B", width=3)
        self.root.after(90, lambda: self.cv.delete("all") or self.redraw())

    # ---------- 抽屉 ----------
    def open_drawer(self):
        if self.page != 0:
            return
        self.drawer_open = True
        self._animate(0.0)

    def close_drawer(self):
        if not self.drawer_open:
            return
        self._animate(1.0, closing=True)

    def _animate(self, start, closing=False):
        steps = 8
        delay = 16

        def step(i):
            k = start + (1 - start) * (i / float(steps))
            self.drawer_shift = 1 - k if closing else k
            if i >= steps:
                self.drawer_open = not closing
                self.drawer_shift = 0.0 if closing else 1.0
            self.redraw()
            if i < steps:
                self.root.after(delay, lambda: step(i + 1))

        step(1)


def build_main_window(root):
    """权限页之后进来：直接搭外壳，root 是那个一直活着的窗口"""
    return Shell(root)
