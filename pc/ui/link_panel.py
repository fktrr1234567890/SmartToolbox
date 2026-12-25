# -*- coding: utf-8 -*-
"""「PC ↔ 手机 互联」面板：绑定 / 传文件 / 投屏 / 遥控 / 记录。

界面跟主界面一样用 PIL 画好整张图再贴到 Canvas 上（这台机器的 Tk 自带字体
画中文会糊、用 Label 还会在 Xvfb 下崩，PIL + Noto 最稳）。
服务在 net/server.py，这里只管界面和调它。
"""

import base64
import io
import os
import subprocess
import sys
import time
import tkinter as tk

from PIL import Image, ImageTk

from . import theme as T
from .render import Canvas

try:                      # 直接 python3 main.py 时，pc/ 就是工作目录
    from net import proto, server as net_server
except ImportError:       # 被当成包导入时
    from ..net import proto, server as net_server

TABS = ("绑定", "传文件", "投屏", "遥控", "记录")
W, H = 720, 660
PAD = 24


def _size(n):
    n = float(n or 0)
    for unit in ("B", "KB", "MB", "GB"):
        if n < 1024 or unit == "GB":
            return ("%d %s" % (n, unit)) if unit == "B" else ("%.1f %s" % (n, unit))
        n /= 1024.0
    return "%.1f GB" % n


class LinkPanel(tk.Toplevel):

    def __init__(self, master, store_dir, server=None, start_tab=0):
        tk.Toplevel.__init__(self, master)
        self.title("PC · 手机 互联")
        self.configure(bg=T.BG)
        self.geometry("%dx%d" % (W, H))
        self.minsize(640, 560)
        self.store_dir = store_dir
        self.srv = server or net_server.LinkServer(store_dir)
        if server is None:
            self.srv.start()

        self.tab = max(0, min(len(TABS) - 1, start_tab))
        self.hits = []
        self.logs = []
        self.nearby = {}
        self.cwd = os.path.expanduser("~")
        self.files = []
        self.frame_img = None      # 手机画面（PIL）
        self.rc_box = (24, 222, W - 24, H - 76)
        self._photo = None

        self.cv = tk.Canvas(self, bg=T.BG, highlightthickness=0, bd=0)
        self.cv.pack(fill="both", expand=True)
        self.cv.bind("<Button-1>", self._click)
        self.protocol("WM_DELETE_WINDOW", self._close)

        self._load_dir()
        self._hide_master()
        self.redraw()
        self.after(250, self._poll)

    # ---------------- 主窗口收放 ----------------
    def _hide_master(self):
        try:
            self.master.withdraw()
        except Exception:
            pass

    def _show_master(self):
        try:
            self.master.deiconify()
            self.master.lift()
        except Exception:
            pass

    # ---------------- 画 ----------------
    def redraw(self):
        img = Image.new("RGB", (W, H), "#0E1422")
        c = Canvas(img, 1.0)
        self.hits = []
        self._paint(c)
        buf = io.BytesIO()
        img.save(buf, "PNG")
        self._photo = tk.PhotoImage(data=base64.b64encode(buf.getvalue()).decode())
        self.cv.delete("all")
        self.cv.create_image(0, 0, image=self._photo, anchor="nw")

    def _btn(self, c, name, x0, y0, x1, y1, label, accent=False, size=10):
        c.round((x0, y0, x1, y1), 10, fill=T.ACCENT if accent else T.CARD_2,
                outline=None if accent else T.STROKE, width=1)
        c.text(((x0 + x1) / 2, (y0 + y1) / 2), label, size,
               "#FFFFFF" if accent else T.TEXT, bold=True, anchor="mm")
        self.hits.append((name, (x0, y0, x1, y1)))

    def _paint(self, c):
        # 标题 + 状态 + 收起
        c.text((PAD, 20), "PC · 手机 互联", 15, T.TEXT, bold=True)
        alive = [s.name for s in self.srv.sessions if s.alive]
        status = ("已连上：" + "、".join(alive)) if alive else "等手机连进来"
        self._btn(c, "close", W - 96, 12, W - 24, 42, "收起", size=9)
        c.text((W - 108, 27), status, 9, T.SUB if alive else T.MUTED, anchor="rm")

        # 页签
        x = PAD
        for i, name in enumerate(TABS):
            on = (i == self.tab)
            c.round((x, 44, x + 78, 78), 17, fill=T.ACCENT if on else T.CARD,
                    outline=None if on else T.STROKE, width=1)
            c.text((x + 39, 61), name, 10, "#FFFFFF" if on else T.SUB, bold=on, anchor="mm")
            self.hits.append(("tab%d" % i, (x, 44, x + 78, 78)))
            x += 86

        [self._tab_pair, self._tab_transfer, self._tab_screen,
         self._tab_remote, self._tab_log][self.tab](c)

    def _lines(self, c, x, y, lines, size, color, step):
        for i, s in enumerate(lines):
            c.text((x, y + i * step), s, size, color)

    # ---------------- 绑定 ----------------
    def _tab_pair(self, c):
        y = 102
        c.text((PAD, y), "方法一 · 输配对码", 11, T.TEXT, bold=True)
        c.round((PAD, y + 14, 300, y + 96), 14, fill=T.CARD, outline=T.STROKE, width=1)
        c.text((PAD + 20, y + 36), self.srv.pair_code, 32, T.TEXT, bold=True)
        self._btn(c, "newcode", 312, y + 14, 412, y + 58, "换一个")
        c.text((312, y + 74), "手机：首页 → 绑定设备 → 输这六位", 9, T.MUTED)

        y = 222
        c.text((PAD, y), "方法二 · 同一 Wi-Fi 自动发现", 11, T.TEXT, bold=True)
        addr = "、".join("%s:%d" % (ip, proto.PORT) for ip in self.srv.ips())
        c.text((PAD, y + 26), addr, 10, T.TEXT)
        c.text((PAD, y + 46), "电脑每 3 秒在局域网喊一声；手机「附近设备」会直接出现，点一下再确认就绑定。",
               9, T.MUTED)

        y = 300
        c.text((PAD, y), "已经绑定的设备", 10, T.SUB, bold=True)
        devs = list(self.srv.devices.values())
        self._lines(c, PAD, y + 22, ["- " + d for d in devs] if devs else ["（还没有）"],
                    10, T.TEXT if devs else T.MUTED, 20)

        y = 384
        c.text((PAD, y), "附近看到的手机", 10, T.SUB, bold=True)
        near = ["- %s   %s" % (n, ip) for ip, n in self.nearby.items()]
        self._lines(c, PAD, y + 22, near if near else ["（正在找…）"],
                    10, T.TEXT if near else T.MUTED, 20)

        c.round((PAD, H - 104, W - PAD, H - 24), 14, fill=T.CARD, outline=T.STROKE, width=1)
        c.text((PAD + 16, H - 82), "两种绑定都会记住设备：下次连上直接能用，不用再输码。",
               10, T.TEXT, bold=True)
        c.text((PAD + 16, H - 58), "配对码重启应用会换新的；记住的设备跟着服务进程走。", 9, T.SUB)

    # ---------------- 传文件 ----------------
    def _load_dir(self):
        try:
            items = []
            for name in sorted(os.listdir(self.cwd)):
                if name.startswith("."):
                    continue
                p = os.path.join(self.cwd, name)
                is_dir = os.path.isdir(p)
                items.append((is_dir, name, 0 if is_dir else os.path.getsize(p), p))
            items.sort(key=lambda it: (not it[0], it[1].lower()))
        except OSError:
            items = []
        self.files = items[:10]

    def _tab_transfer(self, c):
        y = 100
        c.text((PAD, y), "电脑 → 手机", 11, T.TEXT, bold=True)
        c.text((W - PAD, y + 2), "点文件就发，发之前先转成手机能直接打开的格式", 9, T.MUTED, anchor="rm")

        path = self.cwd if len(self.cwd) <= 58 else "…" + self.cwd[-56:]
        c.round((PAD, y + 18, W - 148, y + 50), 10, fill=T.CARD_2, outline=T.STROKE, width=1)
        c.text((PAD + 14, y + 34), path, 9, T.SUB, anchor="lm")
        self._btn(c, "up", W - 132, y + 18, W - PAD, y + 50, "上一级", size=9)

        yy = y + 62
        for i, (is_dir, name, size, _full) in enumerate(self.files):
            c.round((PAD, yy, W - PAD, yy + 30), 8, fill=T.CARD, outline=T.STROKE, width=1)
            c.text((PAD + 14, yy + 15), ("[夹] " if is_dir else "") + name, 10,
                   T.SUB if is_dir else T.TEXT, bold=not is_dir, anchor="lm")
            if not is_dir:
                c.text((W - PAD - 16, yy + 15), _size(size), 9, T.MUTED, anchor="rm")
            self.hits.append(("fs%d" % i, (PAD, yy, W - PAD, yy + 30)))
            yy += 34

        c.text((PAD, H - 168), "手机 → 电脑（落进接收文件夹，转好格式再放进来）", 10, T.SUB, bold=True)
        try:
            rec = sorted(((os.path.getmtime(os.path.join(self.store_dir, n)), n)
                          for n in os.listdir(self.store_dir)
                          if not n.startswith(".incoming-")), reverse=True)[:3]
        except OSError:
            rec = []
        rows = ["- %s    %s" % (n, _size(os.path.getsize(os.path.join(self.store_dir, n))))
                for _t, n in rec] or ["（还没有文件）"]
        self._lines(c, PAD, H - 142, rows, 9, T.TEXT if rec else T.MUTED, 20)
        self._btn(c, "openstore", PAD, H - 86, 176, H - 50, "打开接收文件夹", size=9)

    # ---------------- 投屏 ----------------
    def _tab_screen(self, c):
        y = 100
        c.text((PAD, y), "手机画面 → 电脑", 11, T.TEXT, bold=True)
        self._btn(c, "askscreen", PAD, y + 18, 196, y + 54, "让手机开始投屏", accent=True)
        self._btn(c, "stopscreen", 206, y + 18, 296, y + 54, "停止")
        c.text((308, y + 30), "手机端也可以自己点「投屏 → 投到电脑」", 9, T.MUTED)

        box = (PAD, y + 70, W - PAD, H - 72)
        c.round(box, 14, fill=T.BG_DEEP, outline=T.STROKE, width=1)
        self._frame_in(c, box, "手机开始投屏后，画面出现在这里")
        c.text((PAD, H - 52), "电脑画面 → 手机：手机端点「投屏 → 看电脑」，电脑这边不用再点。",
               9, T.MUTED)

    # ---------------- 遥控 ----------------
    def _tab_remote(self, c):
        y = 100
        c.text((PAD, y), "手机遥控这台电脑", 11, T.TEXT, bold=True)
        on = self.srv.allow_remote
        self._btn(c, "toggleremote", PAD, y + 18, 236, y + 54,
                  "允许遥控：开" if on else "允许遥控：关", accent=on)
        c.text((250, y + 30), "关掉之后谁点都不动，手机也操作不了这台电脑", 9, T.MUTED)

        self._btn(c, "rcscreen", W - 216, y + 18, W - PAD, y + 54, "连接并显示手机画面", size=9)
        c.text((PAD, y + 82), "电脑遥控手机", 11, T.TEXT, bold=True)
        c.text((PAD, y + 104), "手机要开无障碍（第一次会跳系统设置页）；下面这块点哪，手机点哪。",
               9, T.MUTED)

        box = (PAD, y + 120, W - PAD, H - 72)
        self.rc_box = box
        c.round(box, 14, fill=T.BG_DEEP, outline=T.STROKE, width=1)
        self._frame_in(c, box, "点这里＝点手机对应的位置")
        self.hits.append(("rctap", box))

    # ---------------- 记录 ----------------
    def _tab_log(self, c):
        c.round((PAD, 100, W - PAD, H - 36), 14, fill=T.CARD, outline=T.STROKE, width=1)
        lines = self.logs[-22:] or ["（这次还没干活）"]
        self._lines(c, PAD + 16, 118, lines, 9, T.TEXT, 18)

    # ---------------- 画面贴进图里 ----------------
    def _frame_in(self, c, box, hint):
        if self.frame_img is None:
            c.text(((box[0] + box[2]) / 2, (box[1] + box[3]) / 2), hint, 10, T.MUTED, anchor="mm")
            return
        bw, bh = max(1, box[2] - box[0] - 8), max(1, box[3] - box[1] - 8)
        k = min(bw / float(self.frame_img.width), bh / float(self.frame_img.height))
        im = self.frame_img.resize((max(1, int(self.frame_img.width * k)),
                                    max(1, int(self.frame_img.height * k))))
        c.img.paste(im, (int((box[0] + box[2]) / 2 - im.width / 2),
                         int((box[1] + box[3]) / 2 - im.height / 2)))

    # ---------------- 交互 ----------------
    def _click(self, event):
        for name, (x0, y0, x1, y1) in reversed(self.hits):
            if x0 <= event.x <= x1 and y0 <= event.y <= y1:
                self._act(name, event)
                return

    def _act(self, name, event):
        if name == "close":
            self._close()
            return
        if name.startswith("tab"):
            self.tab = int(name[3:])
            self.redraw()
            return
        if name == "newcode":
            self.srv.refresh_code()
            self.redraw()
            return
        if name == "up":
            self.cwd = os.path.dirname(self.cwd.rstrip(os.sep)) or os.sep
            self._load_dir()
            self.redraw()
            return
        if name.startswith("fs"):
            i = int(name[2:])
            if 0 <= i < len(self.files):
                is_dir, _fname, _s, full = self.files[i]
                if is_dir:
                    self.cwd = full
                    self._load_dir()
                else:
                    self._send(full)
                self.redraw()
            return
        if name == "openstore":
            self._open_dir(self.store_dir)
            return
        if name in ("askscreen", "rcscreen"):
            sess = self.srv.first_session()
            if sess:
                sess.send({"t": "screen_on"})
                self._log("让 %s 开始传画面" % sess.name)
            else:
                self._log("还没有手机连上来")
            self.redraw()
            return
        if name == "stopscreen":
            sess = self.srv.first_session()
            if sess:
                sess.send({"t": "screen_off"})
            self.frame_img = None
            self.redraw()
            return
        if name == "toggleremote":
            self.srv.allow_remote = not self.srv.allow_remote
            self._log("遥控这台电脑：" + ("开" if self.srv.allow_remote else "关"))
            self.redraw()
            return
        if name == "rctap":
            sess = self.srv.first_session()
            if not sess:
                self._log("还没有手机连上来")
                return
            x0, y0, x1, y1 = self.rc_box
            nx = (event.x - x0) / float(max(1, x1 - x0))
            ny = (event.y - y0) / float(max(1, y1 - y0))
            if 0 <= nx <= 1 and 0 <= ny <= 1:
                sess.send({"t": "input", "kind": "tap", "x": nx, "y": ny})
                self._log("遥控手机：点了 (%.2f, %.2f)" % (nx, ny))

    def _send(self, path):
        sess = self.srv.first_session()
        if not sess:
            self._log("还没有手机连上来，先绑一台")
            return
        self._log("发送：" + os.path.basename(path))
        try:
            self.srv.push_file(sess, path)
        except Exception as e:
            self._log("发失败：%s" % e)

    def _open_dir(self, path):
        path = os.path.abspath(path)
        try:
            if sys.platform.startswith("win"):
                os.startfile(path)
            elif sys.platform == "darwin":
                subprocess.Popen(["open", path])
            else:
                subprocess.Popen(["xdg-open", path])
        except Exception:
            self._log("打开失败，路径：" + path)

    def _log(self, text):
        self.logs.append(time.strftime("%H:%M:%S ") + text)
        if len(self.logs) > 200:
            self.logs = self.logs[-120:]

    # ---------------- 事件与画面 ----------------
    def _poll(self):
        try:
            if not self.winfo_exists():
                return
        except Exception:
            return

        changed = False
        for _ in range(30):
            try:
                ev = self.srv.events.get_nowait()
            except Exception:
                break
            changed = True
            self._on_event(ev)

        data = self.srv.phone_frame
        if data:
            try:
                im = Image.open(io.BytesIO(data))
                self.frame_img = im.convert("RGB")
                changed = True
            except Exception:
                pass
        if changed:
            self.redraw()
        self.after(250, self._poll)

    def _on_event(self, ev):
        k = ev.get("kind")
        if k == "paired":
            self._log("绑定成功：%s" % ev.get("name"))
            self.srv.refresh_code()
        elif k == "hello":
            self._log("%s 连上来了（%s）" % (ev.get("name"),
                                            "已绑定" if ev.get("paired") else "待绑定"))
        elif k == "disconnect":
            self._log("%s 断开了" % ev.get("name"))
            self.frame_img = None
        elif k == "nearby":
            self.nearby[ev.get("ip")] = ev.get("name")
        elif k == "file_start":
            self._log("开始接收 %s（%s）" % (ev.get("name"), _size(ev.get("size") or 0)))
        elif k == "file_done":
            self._log("%s %s（%s）%s" % ("收到" if ev.get("dir") == "in" else "发出",
                                        ev.get("name"), _size(ev.get("size") or 0),
                                        ev.get("note") or ""))
        elif k == "screen":
            self._log("投屏：" + ("开始" if ev.get("on") else "结束"))
            if not ev.get("on"):
                self.frame_img = None
        elif k == "input":
            self._log("手机操作了电脑（%s）" % ev.get("kind"))
        elif k == "log":
            self._log(ev.get("text") or "")

    def switch(self, idx):
        self.tab = max(0, min(len(TABS) - 1, idx))
        self.redraw()

    def _close(self):
        try:
            self.srv.stop()
        except Exception:
            pass
        self._show_master()
        self.destroy()


def open_panel(master, store_dir, start_tab=0):
    return LinkPanel(master, store_dir, start_tab=start_tab)
