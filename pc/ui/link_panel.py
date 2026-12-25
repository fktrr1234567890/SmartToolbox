# -*- coding: utf-8 -*-
"""「功能面板」：电脑端所有功能都收在这一个窗口里，用上面页签切。

页签：绑定 / 传文件 / 投屏 / 遥控 / 超级下载 / 记录。
界面跟主界面一样用 PIL 画整张图再贴到 Canvas（这台机器的 Tk 控件画中文会糊、
Label/Entry 还会在 Xvfb 下直接崩），所以输入框也是自己画的：按键事件自己收。
"""

import base64
import io
import os
import subprocess
import sys
import threading
import time
import tkinter as tk

from PIL import Image

from . import theme as T
from .render import Canvas

try:                      # 直接 python3 main.py 时，pc/ 就是工作目录
    from net import proto, server as net_server, downloader
except ImportError:       # 被当成包导入时
    from ..net import proto, server as net_server, downloader

TABS = ("绑定", "传文件", "投屏", "遥控", "超级下载", "记录")
W, H = 760, 700
PAD = 24


def _size(n):
    return downloader.human(n)


def _dur(sec):
    sec = int(sec or 0)
    if not sec:
        return ""
    return "%d:%02d" % (sec // 60, sec % 60)


class LinkPanel(tk.Toplevel):

    def __init__(self, master, store_dir, server=None, start_tab=0):
        tk.Toplevel.__init__(self, master)
        self.title("功能面板 · 智能工具箱")
        self.configure(bg=T.BG)
        self.geometry("%dx%d" % (W, H))
        self.minsize(680, 620)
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
        self.frame_img = None
        self.rc_box = (PAD, 222, W - PAD, H - 76)
        self._photo = None

        # ---- 超级下载的状态 ----
        self.dl_dir = os.path.join(os.path.expanduser("~"), "SmartToolbox", "下载")
        os.makedirs(self.dl_dir, exist_ok=True)
        self.url = ""
        self.dlinfo = None       # 探测结果
        self.dlsel = 0           # 选中的清晰度
        self.job = None          # 正在下的任务
        self.dlmsg = ""
        self.popup = None        # 报错弹层 {"text": ...}
        self.probing = False
        self._probe_res = None
        self._done_logged = False

        self.cv = tk.Canvas(self, bg=T.BG, highlightthickness=0, bd=0)
        self.cv.pack(fill="both", expand=True)
        self.cv.bind("<Button-1>", self._click)
        self.cv.focus_set()
        self.bind("<Key>", self._key)
        self.bind("<Escape>", lambda e: self._close_popup())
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
        if self.popup:
            self._paint_popup(c)
        buf = io.BytesIO()
        img.save(buf, "PNG")
        self._photo = tk.PhotoImage(data=base64.b64encode(buf.getvalue()).decode())
        self.cv.delete("all")
        self.cv.create_image(0, 0, image=self._photo, anchor="nw")

    def _btn(self, c, name, x0, y0, x1, y1, label, accent=False, size=10, disable=False):
        c.round((x0, y0, x1, y1), 10, fill=T.ACCENT if (accent and not disable) else T.CARD_2,
                outline=None if (accent and not disable) else T.STROKE, width=1)
        c.text(((x0 + x1) / 2, (y0 + y1) / 2), label, size,
               "#FFFFFF" if (accent and not disable) else (T.MUTED if disable else T.TEXT),
               bold=True, anchor="mm")
        if not disable:
            self.hits.append((name, (x0, y0, x1, y1)))

    def _wrap(self, c, text, size, max_w):
        out = []
        for para in str(text).split("\n"):
            line = ""
            for ch in para:
                if c.tw(line + ch, size) > max_w - 20:
                    out.append(line)
                    line = ch
                else:
                    line += ch
            out.append(line)
        return out

    def _paint(self, c):
        c.text((PAD, 20), "功能面板 · 智能工具箱", 15, T.TEXT, bold=True)
        alive = [s.name for s in self.srv.sessions if s.alive]
        status = ("已连上：" + "、".join(alive)) if alive else "等手机连进来"
        self._btn(c, "close", W - 96, 12, W - 24, 42, "收起", size=9)
        c.text((W - 108, 27), status, 9, T.SUB if alive else T.MUTED, anchor="rm")

        x = PAD
        for i, name in enumerate(TABS):
            on = (i == self.tab)
            c.round((x, 44, x + 74, 78), 17, fill=T.ACCENT if on else T.CARD,
                    outline=None if on else T.STROKE, width=1)
            c.text((x + 37, 61), name, 9.5, "#FFFFFF" if on else T.SUB, bold=on, anchor="mm")
            self.hits.append(("tab%d" % i, (x, 44, x + 74, 78)))
            x += 82

        [self._tab_pair, self._tab_transfer, self._tab_screen,
         self._tab_remote, self._tab_download, self._tab_log][self.tab](c)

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

    # ---------------- 超级下载 ----------------
    def _tab_download(self, c):
        c.text((PAD, 96), "超级下载", 13, T.TEXT, bold=True)
        c.text((PAD + 66, 99), "给个链接，先看清能不能下、能下多大，再全速拉", 9, T.MUTED)

        box = (PAD, 118, W - 148, 158)
        c.round(box, 10, fill=T.CARD_2, outline=T.STROKE, width=1)
        shown = self.url if self.url else "点这里，然后直接打字或 Ctrl+V 粘贴链接"
        c.text((PAD + 14, 138), shown if len(shown) < 78 else "…" + shown[-76:],
               10, T.TEXT if self.url else T.MUTED, anchor="lm")
        if self.url:
            wpx = c.tw((shown if len(shown) < 78 else "…" + shown[-76:]), 10)
            c.line(PAD + 16 + wpx, 128, PAD + 16 + wpx, 150, T.ACCENT, 1.5)
        self.hits.append(("urlbox", box))
        self._btn(c, "paste", W - 138, 118, W - 82, 158, "粘贴", size=9)
        self._btn(c, "clear", W - 74, 118, W - PAD, 158, "清空", size=9)

        self._btn(c, "probe", PAD, 168, 140, 202, "检测" if not self.probing else "检测中…",
                  accent=True, disable=self.probing)
        c.text((152, 185), "先探一遍：视频页会列出清晰度，直链会报出真实大小；打不开就把原始报错弹出来",
               9, T.MUTED, anchor="lm")

        y = 216
        info = self.dlinfo
        if info:
            title = info.get("title") or ""
            c.text((PAD, y), title if len(title) <= 52 else title[:50] + "…",
                   11, T.TEXT, bold=True)
            src = info.get("extractor") or ("文件" if info.get("kind") == "file" else "")
            extra = " · ".join([x for x in [src,
                                            ("时长 " + _dur(info.get("duration"))) if info.get("duration") else "",
                                            info.get("ctype") or ""] if x])
            c.text((PAD, y + 18), extra, 9, T.SUB)
            yy = y + 42
            opts = info.get("options") or []
            for i, o in enumerate(opts[:6]):
                on = (i == self.dlsel)
                c.round((PAD, yy, W - PAD, yy + 26), 8,
                        fill=T.ACCENT_SOFT if on else T.CARD,
                        outline=T.ACCENT if on else T.STROKE, width=1)
                c.draw.ellipse([PAD + 12, yy + 9, PAD + 20, yy + 17],
                               outline=T.ACCENT if on else T.SUB, width=1,
                               fill=T.ACCENT if on else None)
                c.text((PAD + 30, yy + 13), o.get("label") or "", 9.5,
                       T.TEXT if on else T.SUB, anchor="lm")
                self.hits.append(("dopt%d" % i, (PAD, yy, W - PAD, yy + 26)))
                yy += 30
            sel = opts[self.dlsel] if opts else {}
            need = sel.get("size") or 0
            free = downloader.disk_free(self.dl_dir)
            okroom = (not need) or free > need * 1.05
            c.text((PAD, yy + 8), "预计占用：%s" % (_size(need) if need else "大小未知（下起来才知道）"),
                   10, T.TEXT if okroom else T.ACCENT, bold=True)
            c.text((PAD + 300, yy + 8), "磁盘剩余：%s" % _size(free), 10,
                   T.SUB if okroom else T.ACCENT)
            ybtn = yy + 26
        else:
            c.round((PAD, y, W - PAD, y + 116), 12, fill=T.CARD, outline=T.STROKE, width=1)
            c.text((PAD + 16, y + 22), "还没检测", 10, T.TEXT, bold=True)
            for i, s in enumerate([
                    "1. 粘一个视频页或文件直链进来（B 站、YouTube、抖音、任意下载直链都行）",
                    "2. 点「检测」：能下会列出清晰度和预估大小；不能下会弹原始报错",
                    "3. 选一档 → 点「开始下载」，多线程抢带宽，速度 / 剩余时间看下面"]):
                c.text((PAD + 16, y + 46 + i * 22), s, 9, T.SUB)
            ybtn = y + 132

        busy = bool(self.job and self.job.running)
        self._btn(c, "go", PAD, ybtn, 148, ybtn + 36, "开始下载", accent=True, disable=busy)
        self._btn(c, "cancel_dl", 158, ybtn, 240, ybtn + 36, "取消", disable=not busy)
        self._btn(c, "open_dl", 250, ybtn, 380, ybtn + 36, "打开下载文件夹", size=9)

        py = ybtn + 50
        bar = (PAD, py, W - PAD, py + 12)
        c.round((bar[0], bar[1], bar[2], bar[3]), 6, fill=T.CARD_2)
        job = self.job
        if job and job.total:
            k = min(1.0, job.done / float(job.total))
            c.round((bar[0], bar[1], bar[0] + max(2, (bar[2] - bar[0]) * k), bar[3]), 6, fill=T.ACCENT)
            c.text((PAD, py + 20), "%s  ·  %.1f%%  ·  %s / %s  ·  %s/s  ·  剩 %s"
                   % (job.status, k * 100, _size(job.done), _size(job.total),
                      _size(job.speed), _dur(job.eta) or "—"), 9, T.TEXT)
        elif job:
            c.text((PAD, py + 20), "%s  ·  %s%s" % (job.status, _size(job.done),
                                                    ("  ·  " + _size(job.speed) + "/s") if job.speed else ""),
                   9, T.TEXT)
        else:
            c.text((PAD, py + 20), self.dlmsg or "下好的文件存到：%s" % self.dl_dir, 9, T.MUTED)

        msg = ""
        color = T.SUB
        if self.popup:
            msg = self.popup.get("text") or ""
        elif job and job.status == "失败":
            msg = "失败：" + (job.error or "")
            color = T.ACCENT
        elif job and job.status == "完成":
            msg = "已保存：" + (job.path or job.dir)
            color = T.TEXT
        if msg:
            area = (PAD, py + 40, W - PAD, H - 24)
            c.round(area, 10, fill=T.CARD, outline=T.STROKE, width=1)
            for i, line in enumerate(self._wrap(c, msg, 9, area[2] - area[0])[:6]):
                c.text((area[0] + 12, area[1] + 14 + i * 16), line, 9, color)

    # ---------------- 记录 ----------------
    def _tab_log(self, c):
        c.round((PAD, 100, W - PAD, H - 36), 14, fill=T.CARD, outline=T.STROKE, width=1)
        lines = self.logs[-24:] or ["（这次还没干活）"]
        self._lines(c, PAD + 16, 118, lines, 9, T.TEXT, 18)

    # ---------------- 报错弹层 ----------------
    def _paint_popup(self, c):
        bw, bh = W - 120, 260
        x0, y0 = (W - bw) / 2, (H - bh) / 2
        scrim = Image.new("RGBA", (W, H), (0, 0, 0, 150))
        c.img.paste(scrim, (0, 0), scrim)
        c.round((x0, y0, x0 + bw, y0 + bh), 16, fill="#1B2536", outline=T.ACCENT, width=1.5)
        c.text((x0 + 22, y0 + 20), "链接打不开", 13, T.ACCENT, bold=True)
        c.text((x0 + 22, y0 + 44), "下面是原始报错，照着这条找 bug：", 9, T.SUB)
        lines = self._wrap(c, self.popup.get("text") or "", 9, bw - 44)[:8]
        for i, s in enumerate(lines):
            c.text((x0 + 22, y0 + 68 + i * 17), s, 9, T.TEXT)
        self._btn(c, "closepop", x0 + bw - 130, y0 + bh - 52, x0 + bw - 22, y0 + bh - 18,
                  "知道了", accent=True)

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

    # ---------------- 键盘 ----------------
    def _key(self, e):
        if self.tab != 4 or self.popup:
            return
        if e.keysym == "BackSpace":
            self.url = self.url[:-1]
        elif e.keysym in ("Return", "KP_Enter"):
            self._probe()
            return
        elif e.keysym in ("v", "V") and (e.state & 4):
            self._paste()
            return
        elif len(e.char) == 1 and e.char.isprintable():
            self.url = (self.url + e.char)[:400]
        else:
            return
        self.redraw()

    def _paste(self):
        try:
            txt = self.clipboard_get()
        except Exception:
            self.dlmsg = "剪贴板里没有文字"
            self.redraw()
            return
        self.url = (txt or "").strip().split("\n")[0][:400]
        self.dlinfo = None
        self.dlmsg = ""
        self.redraw()

    # ---------------- 探测 / 下载 ----------------
    def _probe(self):
        url = (self.url or "").strip()
        if not url:
            self._error("链接是空的：先把地址打进来，或点「粘贴」")
            return
        if self.probing:
            return
        self.probing = True
        self.dlinfo = None
        self.dlmsg = "正在探测…"
        self.redraw()

        def work():
            try:
                self._probe_res = downloader.probe(url)
            except Exception as ex:
                self._probe_res = {"ok": False, "error": "%s: %s" % (type(ex).__name__, ex)}

        threading.Thread(target=work, daemon=True).start()

    def _error(self, text):
        self.popup = {"text": text}
        self._log("报错：" + str(text).split("\n")[0])
        self.redraw()

    def _close_popup(self):
        if self.popup:
            self.popup = None
            self.redraw()

    def _start_download(self):
        if not self.dlinfo:
            self._error("还没检测：先点「检测」，看清能下什么再点开始")
            return
        opts = self.dlinfo.get("options") or []
        if not opts:
            self._error("这次探测没给出可下的格式")
            return
        o = opts[self.dlsel]
        fmt = o.get("id") or "best"
        if self.dlinfo.get("kind") == "file":
            fmt = "direct"
        job = downloader.Job(self.dlinfo["url"], self.dl_dir, fmt_id=fmt,
                             name_hint=self.dlinfo.get("title") or "",
                             threads=8, merge=bool(o.get("need_merge")))
        self.job = job
        job.start()
        self._log("开始下载：%s（%s）" % (self.dlinfo.get("title"), o.get("label")))
        self.redraw()

    # ---------------- 交互 ----------------
    def _click(self, event):
        for name, (x0, y0, x1, y1) in reversed(self.hits):
            if x0 <= event.x <= x1 and y0 <= event.y <= y1:
                if self.popup and name != "closepop":
                    return
                self._act(name, event)
                return

    def _act(self, name, event):
        if name == "closepop":
            self._close_popup()
            return
        if name == "close":
            self._close()
            return
        if name.startswith("tab"):
            self.tab = int(name[3:])
            self.cv.focus_set()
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
            return
        if name == "urlbox":
            try:
                self.focus_force()
            except Exception:
                pass
            self.cv.focus_force()
            self.cv.focus_set()
            self.dlmsg = "输入框已就绪：直接打字，或按 Ctrl+V 粘贴"
            self.redraw()
            return
        if name == "paste":
            self._paste()
            return
        if name == "clear":
            self.url = ""
            self.dlinfo = None
            self.dlmsg = ""
            self.redraw()
            return
        if name == "probe":
            self._probe()
            return
        if name.startswith("dopt"):
            i = int(name[4:])
            opts = (self.dlinfo or {}).get("options") or []
            if 0 <= i < len(opts):
                self.dlsel = i
                self.redraw()
            return
        if name == "go":
            self._start_download()
            return
        if name == "cancel_dl":
            if self.job:
                self.job.cancel()
                self._log("已取消下载")
            self.redraw()
            return
        if name == "open_dl":
            self._open_dir(self.dl_dir)
            return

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

        if self.probing and self._probe_res is not None:
            res = self._probe_res
            self._probe_res = None
            self.probing = False
            if res.get("ok"):
                self.dlinfo = res
                self.dlsel = 0
                self.dlmsg = ""
                self._log("探测成功：%s（%d 个选项）" % (res.get("title"), len(res.get("options") or [])))
            else:
                self.dlinfo = None
                self._error(res.get("error") or "未知错误")
            changed = True

        if self.job and self.job.status == "完成" and not self._done_logged:
            self._done_logged = True
            self._log("下载完成：" + os.path.basename(self.job.path or ""))
        if self.job and self.job.status in ("准备中", "下载中", "合并中"):
            self._done_logged = False
            changed = True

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
        self.cv.focus_set()
        self.redraw()

    def _close(self):
        try:
            if self.job:
                self.job.cancel()
        except Exception:
            pass
        try:
            self.srv.stop()
        except Exception:
            pass
        self._show_master()
        self.destroy()


def open_panel(master, store_dir, start_tab=0):
    return LinkPanel(master, store_dir, start_tab=start_tab)
