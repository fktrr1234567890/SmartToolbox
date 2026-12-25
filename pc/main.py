# -*- coding: utf-8 -*-
"""智能工具箱 · 电脑端入口

先播约 2 秒启动界面（应用图标 + 「让功能变为免费」），再扫一遍权限，最后进主界面。
换自己的功能页：只改 build_main_window 就行，启动页和权限页不用动。
"""

from splash import show_then
from permissions import gate
from ui import shell


def build_main_window(root):
    """权限页之后来这儿：搭主界面外壳（四个板块 + 底部毛玻璃栏 + 左侧抽屉）"""
    return shell.build_main_window(root)


def start(root):
    """启动页之后先过权限扫描：都齐了直接进主界面，缺什么出权限页"""
    gate(root, build_main_window)


if __name__ == "__main__":
    show_then(start, duration_ms=2000)
