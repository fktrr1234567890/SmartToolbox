# -*- coding: utf-8 -*-
"""「音为有你」电脑端：音频修复 / 转格式 / 修复错误格式 / 修复编码 / 提取音频 / 器乐分离 / 剪辑。

全部调本机 ffmpeg，不联网、不消耗额度。界面跟主界面一样用 PIL 画整张图，
输入框自己画（Tk 的 Entry/Label 在这套环境里会崩）。
"""

import io
import base64
import os
import subprocess
import threading
import time
import tkinter as tk

from PIL import Image

from . import theme as T
from .render import Canvas

W, H = 760, 660
PAD = 24

ITEMS = [
    ("repair", "音频修复", "原样重封装，不行就重编码"),
    ("mp3", "转格式", "转成 MP3（-q:a 2）"),
    ("fixfmt", "修复错误格式", "按真实格式重新封装"),
    ("fixenc", "修复编码", "统一 48kHz 立体声 AAC"),
    ("extract", "提取音频", "从视频里把音轨抽出来"),
    ("separate", "器乐分离", "抽伴奏（人声消除）"),
    ("clip", "剪辑", "按起点 / 终点裁一段"),
]


def _human(n):
    if not n:
        return "0B"
    for u in ("B", "KB", "MB", "GB"):
        if n < 1024 or u == "GB":
            return ("%.0f%s" % (n, u)) if u == "B" else ("%.1f%s" % (n, u))
        n /= 1024.0


class SoundPanel(tk.Toplevel):

    def __init__(self, master):
        tk.Toplevel.__init__(self, master)
        self.title("音为有你 · 智能工具箱")
        self.configure(bg=T.BG)
        self.geometry("%dx%d" % (W, H))
        self.out_dir = os.path.join(os.path.expanduser("~"), "音为有你", "输出")
        os.makedirs(self.out_dir, exist_ok=True)

        self.hits = []
        self.logs = []
        self.busy = False
        self.pick = None          # 选中的输入文件
        self.focus = None         # 正在输入的是 start 还是 end
        self.t_start = ""
        self.t_end = ""
        self._photo = None
        self._t0 = time.time()

        self.cv = tk.Canvas(self, bg=T.BG, highlightthickness=0, bd=0)
        self.cv.pack(fill="both", expand=True)
        self.cv.bind("<Button-1>", self._click)
        self.cv.bind("<Key>", self._key)
        self.cv.focus_set()
        self.bind("<Escape>", lambda e: self._close())
        self.protocol("WM_DELETE_WINDOW", self._close)

        self._log("输出目录：" + self.out_dir)
        self._log("点一个功能 → 选文件 → 自动处理；没装 ffmpeg 会直接报出来")
        self.redraw()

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

    def _btn(self, c, name, box, label, accent=False, size=10, sub=None):
        x0, y0, x1, y1 = box
        c.round(box, 12, fill=T.ACCENT if accent else T.CARD,
                outline=None if accent else T.STROKE, width=1)
        c.text((x0 + 16, y0 + (20 if sub else (y1 - y0) / 2)), label, size,
               "#FFFFFF" if accent else T.TEXT, bold=True, anchor="lm")
        if sub:
            c.text((x0 + 16, y0 + 38), sub, 8.5, "#FFFFFF" if accent else T.SUB, anchor="lm")
        self.hits.append((name, box))

    def _paint(self, c):
        c.text((PAD, 20), "音为有你", 18, T.TEXT, bold=True)
        c.text((PAD, 46), "音频修复 · 转格式 · 修复错误格式 · 修复编码 · 提取音频 · 器乐分离 · 剪辑", 9.5, T.SUB)
        c.text((PAD, 62), "全部在本机用 ffmpeg 跑，不联网、不消耗额度", 9, T.MUTED)
        self._btn(c, "close", (W - 96, 14, W - 24, 44), "关闭", size=9)

        # 功能卡：两列四行
        y = 88
        bw = (W - PAD * 2 - 12) / 2
        for i, (key, label, sub) in enumerate(ITEMS):
            col = i % 2
            row = i // 2
            x = PAD + col * (bw + 12)
            top = y + row * 62
            self._btn(c, "run:" + key, (x, top, x + bw, top + 52), label, sub=sub, size=11)

        # 剪辑的起止秒（自己画的输入框）
        cy = y + 4 * 62 + 4
        c.text((PAD, cy), "剪辑起止（秒）：", 10, T.SUB)
        bw2 = 120
        bx = PAD + 110
        for name, label, val in (("in:start", "起点", self.t_start), ("in:end", "终点", self.t_end)):
            box = (bx, cy - 14, bx + bw2, cy + 14)
            c.round(box, 9, fill=T.CARD_2,
                    outline=T.ACCENT if self.focus == name.split(":")[1] else T.STROKE, width=1.5)
            shown = val if val else label
            c.text((bx + 12, cy), shown if len(shown) < 12 else val[-11:], 10,
                   T.TEXT if val else T.MUTED, anchor="lm")
            if val and self.focus == name.split(":")[1]:
                wpx = c.tw(shown if len(shown) < 12 else val[-11:], 10)
                c.line(bx + 14 + wpx, cy - 8, bx + 14 + wpx, cy + 8, T.ACCENT, 1.4)
            self.hits.append((name, box))
            bx += bw2 + 12
        c.text((bx + 6, cy), "剪辑时这两个才用得上", 9, T.MUTED, anchor="lm")

        # 当前选中的文件
        fy = cy + 26
        fname = os.path.basename(self.pick) if self.pick else "（还没选文件）"
        c.text((PAD, fy), "当前文件：" + (fname if len(fname) <= 62 else "…" + fname[-60:]), 9.5,
               T.TEXT if self.pick else T.MUTED)

        # 日志
        top = fy + 18
        c.round((PAD, top, W - PAD, H - 80), 12, fill=T.CARD, outline=T.STROKE, width=1)
        lines = self.logs[-13:]
        for i, s in enumerate(lines):
            c.text((PAD + 12, top + 14 + i * 17), s[:96], 9, T.TEXT if i < len(lines) - 1 else T.SUB)

        self._btn(c, "open", (PAD, H - 62, 210, H - 26), "打开输出文件夹", size=9)
        c.text((226, H - 44), "输出：%s" % self.out_dir, 8.5, T.MUTED, anchor="lm")

    # ---------------- 交互 ----------------
    def _click(self, e):
        for name, (x0, y0, x1, y1) in reversed(self.hits):
            if x0 <= e.x <= x1 and y0 <= e.y <= y1:
                self._act(name)
                return

    def _act(self, name):
        if name == "close":
            self._close()
        elif name == "open":
            self._open_dir()
        elif name in ("in:start", "in:end"):
            self.focus = name.split(":")[1]
            self.cv.focus_force()
            self.cv.focus_set()
            self.redraw()
        elif name.startswith("run:"):
            self._run(name[4:])

    def _key(self, e):
        if not self.focus:
            return
        if e.keysym == "BackSpace":
            val = self.t_start if self.focus == "start" else self.t_end
            val = val[:-1]
        elif len(e.char) == 1 and e.char.isdigit():
            val = (self.t_start if self.focus == "start" else self.t_end) + e.char
            val = val[-6:]
        else:
            return
        if self.focus == "start":
            self.t_start = val
        else:
            self.t_end = val
        self.redraw()

    def _open_dir(self):
        try:
            subprocess.Popen(["xdg-open", self.out_dir])
        except Exception:
            self._log("文件夹：" + self.out_dir)

    def _log(self, s):
        self.logs.append(s)
        if len(self.logs) > 200:
            self.logs = self.logs[-120:]

    def redraw_later(self):
        self.after(50, self.redraw)

    # ---------------- 干活 ----------------
    def _pick_file(self, kind):
        try:
            from tkinter import filedialog
            types = [("视频", "*.mp4 *.mov *.mkv *.avi *.webm"), ("所有文件", "*.*")] \
                if kind == "extract" else [("音频", "*.mp3 *.m4a *.wav *.flac *.aac *.ogg"), ("所有文件", "*.*")]
            p = filedialog.askopenfilename(title="选一个文件", filetypes=types)
        except Exception as ex:
            self._log("打开选择框失败：%s（直接把文件路径填到 ~/音为有你/输入 里也行）" % ex)
            self.redraw()
            return None
        return p or None

    def _run(self, kind):
        if self.busy:
            self._log("上一个还在跑，等它完")
            self.redraw()
            return
        if kind == "clip" and not (self.t_start and self.t_end and int(self.t_end) > int(self.t_start)):
            self._log("剪辑要先把起点 / 终点填上，终点要比起点大")
            self.redraw()
            return
        path = self._pick_file(kind)
        if not path:
            return
        self.pick = path
        self.busy = True
        self._log("开始：%s ← %s" % (dict((k, l) for k, l, _s in ITEMS).get(kind, kind),
                                     os.path.basename(path)))
        self.redraw()
        threading.Thread(target=self._work, args=(kind, path), daemon=True).start()

    def _ext_of(self, kind, path):
        if kind == "mp3":
            return "mp3"
        if kind == "fixfmt":
            return self._real_ext(path)
        return "m4a"

    def _real_ext(self, path):
        try:
            out = subprocess.run(
                ["ffprobe", "-v", "error", "-show_entries", "format=format_name",
                 "-of", "default=nw=1:nk=1", path],
                capture_output=True, text=True, timeout=30).stdout.lower()
        except Exception:
            out = ""
        for key, ext in (("mp3", "mp3"), ("wav", "wav"), ("flac", "flac"),
                         ("ogg", "ogg"), ("aac", "m4a"), ("mov", "m4a"), ("mp4", "m4a")):
            if key in out:
                return ext
        return "m4a"

    def _cmd(self, kind, src, dst):
        s = self.t_start or "0"
        e = self.t_end or "0"
        if kind == "repair":
            return ["ffmpeg", "-y", "-i", src, "-c", "copy", "-movflags", "+faststart", dst]
        if kind == "mp3":
            return ["ffmpeg", "-y", "-i", src, "-vn", "-c:a", "libmp3lame", "-q:a", "2", dst]
        if kind == "fixfmt":
            return ["ffmpeg", "-y", "-i", src, "-c", "copy", dst]
        if kind == "fixenc":
            return ["ffmpeg", "-y", "-i", src, "-ar", "48000", "-ac", "2",
                    "-c:a", "aac", "-b:a", "192k", dst]
        if kind == "extract":
            return ["ffmpeg", "-y", "-i", src, "-vn", "-c:a", "aac", "-b:a", "192k", dst]
        if kind == "separate":
            return ["ffmpeg", "-y", "-i", src, "-af", "pan=stereo|c0=c0-c1|c1=c1-c0",
                    "-c:a", "aac", "-b:a", "192k", dst]
        if kind == "clip":
            return ["ffmpeg", "-y", "-ss", s, "-to", e, "-i", src, "-c", "copy", dst]
        return ["ffmpeg", "-y", "-i", src, dst]

    def _work(self, kind, src):
        base = os.path.splitext(os.path.basename(src))[0]
        ext = self._ext_of(kind, src)
        dst = os.path.join(self.out_dir, "%s_%s.%s" % (base, kind, ext))
        cmd = self._cmd(kind, src, dst)
        try:
            p = subprocess.run(cmd, capture_output=True, text=True, timeout=3600)
        except FileNotFoundError:
            self._done(False, "找不到 ffmpeg：先安装（Debian/Ubuntu: sudo apt install ffmpeg；Windows 把 ffmpeg.exe 放进 PATH）")
            return
        except subprocess.TimeoutExpired:
            self._done(False, "跑太久了，掐掉")
            return
        if p.returncode == 0 and os.path.exists(dst):
            if kind == "repair" and os.path.getsize(dst) < 1024:
                # 重封装出来是空的 → 重编码一次
                self._log("重封装没成，改用重编码再试一次…")
                self.redraw()
                cmd2 = ["ffmpeg", "-y", "-i", src, "-c:a", "aac", "-b:a", "192k", dst]
                p2 = subprocess.run(cmd2, capture_output=True, text=True)
                if p2.returncode == 0 and os.path.exists(dst):
                    self._done(True, dst)
                else:
                    self._done(False, (p2.stderr or "").strip().splitlines()[-6:])
                return
            self._done(True, dst)
        else:
            tail = [x for x in (p.stderr or "").strip().splitlines() if x.strip()][-6:]
            self._done(False, "\n".join(tail) or "ffmpeg 没给出原因（退出码 %s）" % p.returncode)

    def _done(self, ok, info):
        if ok:
            self._log("完成 ✓ %s（%s）" % (os.path.basename(info), _human(os.path.getsize(info))))
        else:
            first = str(info).split("\n")[0]
            self._log("失败 ✗ " + first)
            for line in str(info).split("\n")[1:]:
                self._log("  " + line)
        self.busy = False
        self.after(50, self.redraw)

    def _close(self):
        try:
            self.master.deiconify()
        except Exception:
            pass
        self.destroy()


def open_sound(master):
    return SoundPanel(master)
