# -*- coding: utf-8 -*-
"""电脑端主界面外壳：四个板块 + 底部毛玻璃栏 + 左侧抽屉。

界面是 render.py 用 PIL 画好的整图，这里只负责把图贴到 Canvas 上、处理点击、切板块。
跟手机端 MainActivity 的分工一样：壳子管切换，页面自己画自己。
"""

import base64
import io
import tkinter as tk

from . import render
from . import theme as T

WIDTH = 860
HEIGHT = 700
DENSITY = 1.4          # 1.4 倍：860px 宽约等于 614dp，按钮排三列


class Shell(object):
    def __init__(self, root, page_index=0):
        self.root = root
        self.page = page_index
        self.drawer_open = False
        self.drawer_shift = 0.0
        self.hits = []
        self._photo = None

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
        # 拖窗口的时候别每次都重画，停一下再画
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
            idx = int(name[3:])
            self.page = idx
            self.drawer_open = False
            self.drawer_shift = 0.0
            self.redraw()
        elif name.startswith("row"):
            self.close_drawer()      # 抽屉条目：都还是占位，点了就收起来
        elif name == "btn":
            self._flash()            # 占位按钮：点一下只闪一下

    def _flash(self):
        self.cv.create_rectangle(0, 0, WIDTH, HEIGHT, outline=T.ACCENT, width=3)
        self.root.after(90, self.redraw)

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
        steps = 6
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
