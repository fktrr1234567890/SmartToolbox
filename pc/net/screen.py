# -*- coding: utf-8 -*-
"""电脑端屏幕采集：截一张当前屏幕，缩到合适的宽度，压成 JPEG 再发出去。"""

import io
import shutil
import subprocess
import tempfile
import os

MAX_W = 900
QUALITY = 58


def _grab_pillow():
    from PIL import ImageGrab
    return ImageGrab.grab()


def _grab_scrot():
    if not shutil.which("scrot"):
        return None
    fd, path = tempfile.mkstemp(suffix=".png")
    os.close(fd)
    try:
        subprocess.run(["scrot", "-o", "-z", path], check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=8)
        from PIL import Image
        return Image.open(path).copy()
    except Exception:
        return None
    finally:
        try:
            os.remove(path)
        except OSError:
            pass


def _grab_import():
    """ImageMagick 的 import：没有 scrot 时兜底，X11 下能用"""
    if not shutil.which("import"):
        return None
    fd, path = tempfile.mkstemp(suffix=".png")
    os.close(fd)
    try:
        subprocess.run(["import", "-window", "root", path], check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=8)
        from PIL import Image
        return Image.open(path).copy()
    except Exception:
        return None
    finally:
        try:
            os.remove(path)
        except OSError:
            pass


def grab():
    """返回一张 PIL 图片，可能的方便调用方式都试一遍，全都不行返回 None"""
    for fn in (_grab_pillow, _grab_scrot, _grab_import):
        try:
            im = fn()
            if im is not None:
                return im
        except Exception:
            continue
    return None


def frame_jpeg(max_w=MAX_W, quality=QUALITY):
    """截一帧并压成 JPEG bytes；截不到返回 (None, 原因)"""
    im = grab()
    if im is None:
        return None, "这台电脑截不了屏（没有可用的屏幕捕获接口）"
    try:
        if im.width > max_w:
            h = int(im.height * max_w / float(im.width))
            im = im.resize((max_w, max(1, h)))
        if im.mode != "RGB":
            im = im.convert("RGB")
        buf = io.BytesIO()
        im.save(buf, "JPEG", quality=quality, optimize=True)
        return buf.getvalue(), ""
    except Exception as e:
        return None, "压缩画面失败（%s）" % e


def screen_size():
    im = grab()
    if im is None:
        return None
    return im.width, im.height
