# -*- coding: utf-8 -*-
"""格式转换：文件落地前先按规则转成「正常格式」，转不了就原样留着并说明原因。

图片用 Pillow，音视频用系统里的 ffmpeg（有就用，没有就跳过）。
"""

import os
import shutil
import subprocess

IMAGE_TO_JPG = (".webp", ".heic", ".heif", ".bmp", ".tif", ".tiff", ".gif", ".avif")
IMAGE_TO_PNG = (".webp2",)  # 占位，以后再补
AUDIO_TO_MP3 = (".m4a", ".aac", ".amr", ".ogg", ".opus", ".flac", ".wav", ".wma")
VIDEO_TO_MP4 = (".mov", ".mkv", ".avi", ".wmv", ".flv", ".3gp", ".ts", ".m4v")
TEXT_KEEP = (".txt", ".md", ".csv", ".json", ".log", ".ini", ".yaml", ".yml")


def _ffmpeg():
    return shutil.which("ffmpeg")


def _uniq(path):
    if not os.path.exists(path):
        return path
    base, ext = os.path.splitext(path)
    i = 2
    while os.path.exists("%s-%d%s" % (base, i, ext)):
        i += 1
    return "%s-%d%s" % (base, i, ext)


def _convert_image(src, ext, out_ext):
    try:
        from PIL import Image
    except ImportError:
        return None, "这台电脑没装 Pillow，图片没转"
    try:
        im = Image.open(src)
        if getattr(im, "is_animated", False):
            im.seek(0)
        if out_ext == ".jpg":
            if im.mode in ("RGBA", "LA", "P"):
                im = im.convert("RGBA")
                bg = Image.new("RGB", im.size, (14, 20, 34))
                bg.paste(im, mask=im.split()[-1])
                im = bg
            else:
                im = im.convert("RGB")
            out = _uniq(os.path.splitext(src)[0] + ".jpg")
            im.save(out, "JPEG", quality=92)
            return out, "图片转成 JPG（手机拍的格式电脑上不好直接看）"
        out = _uniq(os.path.splitext(src)[0] + out_ext)
        im.save(out)
        return out, "图片转成 %s" % out_ext.lstrip(".").upper()
    except Exception as e:  # HEIC 之类的要额外插件
        return None, "这种图片格式这台电脑转不了（%s），按原格式给你留着" % type(e).__name__


def _convert_av(src, ext, args, out_ext, note):
    ff = _ffmpeg()
    if not ff:
        return None, "没装 ffmpeg，%s 按原格式留着" % ext.lstrip(".")
    out = _uniq(os.path.splitext(src)[0] + out_ext)
    cmd = [ff, "-y", "-i", src] + args + [out]
    try:
        p = subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=600)
        if p.returncode != 0 or not os.path.exists(out) or os.path.getsize(out) == 0:
            raise RuntimeError("ffmpeg 退出码 %d" % p.returncode)
        return out, note
    except Exception as e:
        if os.path.exists(out):
            try:
                os.remove(out)
            except OSError:
                pass
        return None, "转换失败（%s），按原格式留着" % e


def convert(path):
    """返回 (最终路径, 说明)。转不了就返回原路径 + 原因。"""
    ext = os.path.splitext(path)[1].lower()
    if ext in IMAGE_TO_JPG:
        out, note = _convert_image(path, ext, ".jpg")
        return (out, note) if out else (path, note)
    if ext in AUDIO_TO_MP3:
        out, note = _convert_av(path, ext, ["-vn", "-c:a", "libmp3lame", "-q:a", "2"], ".mp3",
                                "音频转成 MP3（什么播放器都能放）")
        return (out, note) if out else (path, note)
    if ext in VIDEO_TO_MP4:
        out, note = _convert_av(path, ext, ["-c:v", "libx264", "-preset", "veryfast",
                                           "-crf", "23", "-c:a", "aac", "-b:a", "128k",
                                           "-movflags", "+faststart"], ".mp4",
                                "视频转成 MP4（H.264，手机电脑都能直接播）")
        return (out, note) if out else (path, note)
    if ext in TEXT_KEEP:
        return path, "本来就是通用格式，不用转"
    if ext in (".doc", ".xls", ".ppt"):
        return path, "老版 Office 文件按原样给你，用 WPS/Office 打开"
    if ext in (".docx", ".xlsx", ".pptx", ".pdf", ".zip", ".rar", ".7z", ".apk"):
        return path, "通用格式，原样接收"
    return path, "不认识的格式，原样接收"
