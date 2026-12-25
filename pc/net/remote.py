# -*- coding: utf-8 -*-
"""电脑端被遥控：把手机发来的坐标/按键变成真的鼠标键盘动作。

Windows 用 ctypes 调系统接口；Linux 走 xdotool；都没有就返回 False，由界面提示。
坐标一律是 0~1 的比例，乘上当前屏幕尺寸就是像素位置。
"""

import ctypes
import ctypes.wintypes as wt
import platform
import shutil
import subprocess
import sys


def _screen_size_windows():
    u = ctypes.windll.user32
    return u.GetSystemMetrics(0), u.GetSystemMetrics(1)


def _screen_size_xdotool():
    try:
        out = subprocess.run(["xdotool", "getdisplaygeometry"], capture_output=True, timeout=5)
        w, h = out.stdout.decode().split()
        return int(w), int(h)
    except Exception:
        return 1920, 1080


def available():
    if platform.system() == "Windows":
        return True
    return shutil.which("xdotool") is not None


def screen_size():
    if platform.system() == "Windows":
        return _screen_size_windows()
    return _screen_size_xdotool()


# ---------------- Windows ----------------
def _win_move(x, y):
    ctypes.windll.user32.SetCursorPos(int(x), int(y))


def _win_click(x, y, right=False):
    u = ctypes.windll.user32
    u.SetCursorPos(int(x), int(y))
    down, up = (0x0008, 0x0010) if right else (0x0002, 0x0004)
    u.mouse_event(down, 0, 0, 0, 0)
    u.mouse_event(up, 0, 0, 0, 0)


def _win_wheel(delta):
    ctypes.windll.user32.mouse_event(0x0800, 0, 0, int(delta), 0)


def _win_key(code):
    u = ctypes.windll.user32
    u.keybd_event(code, 0, 0, 0)
    u.keybd_event(code, 0, 2, 0)


# ---------------- X11 (xdotool) ----------------
def _xd(*args):
    try:
        subprocess.run(["xdotool"] + list(args), check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=5)
        return True
    except Exception:
        return False


def move(nx, ny):
    w, h = screen_size()
    x, y = nx * w, ny * h
    if platform.system() == "Windows":
        _win_move(x, y)
        return True
    return _xd("mousemove", str(int(x)), str(int(y)))


def tap(nx, ny, button=1):
    w, h = screen_size()
    x, y = nx * w, ny * h
    if platform.system() == "Windows":
        _win_click(x, y, right=(button == 3))
        return True
    return _xd("mousemove", str(int(x)), str(int(y)), "click", str(int(button)))


def double_tap(nx, ny):
    w, h = screen_size()
    x, y = nx * w, ny * h
    if platform.system() == "Windows":
        _win_click(x, y)
        _win_click(x, y)
        return True
    return _xd("mousemove", str(int(x)), str(int(y)), "click", "--repeat", "2", "1")


def scroll(delta):
    if platform.system() == "Windows":
        _win_wheel(delta)
        return True
    btn = "4" if delta > 0 else "5"
    return _xd("click", "--repeat", str(max(1, abs(int(delta)) // 120)), btn)


def key(name):
    """name 是 Android 那边给的键名：enter/backspace/esc/tab/space/up/down/left/right 或单字符"""
    table = {
        "enter": "Return", "backspace": "BackSpace", "esc": "Escape", "tab": "Tab",
        "space": "space", "up": "Up", "down": "Down", "left": "Left", "right": "Right",
        "del": "Delete", "home": "Home", "end": "End",
    }
    if platform.system() == "Windows":
        vk = {"enter": 0x0D, "backspace": 0x08, "esc": 0x1B, "tab": 0x09, "space": 0x20,
              "left": 0x25, "up": 0x26, "right": 0x27, "down": 0x28}.get(name)
        if vk is None and len(name) == 1:
            vk = ord(name.upper())
        if vk:
            _win_key(vk)
            return True
        return False
    k = table.get(name, name)
    return _xd("key", k)


def type_text(text):
    if platform.system() == "Windows":
        for ch in text:
            key(ch)
        return True
    return _xd("type", "--delay", "20", text)
