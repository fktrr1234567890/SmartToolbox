#!/usr/bin/env python3
# 纯本地绘制「智能工具箱」应用图标：一个正常摆着的红色铁皮工具箱
# 不用任何在线/付费生成服务，PIL 手绘 + 超采样抗锯齿

import os
import sys
from PIL import Image, ImageDraw, ImageFilter

S = 3                      # 超采样倍数
W = 1024 * S               # 工作画布
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
os.makedirs(OUT, exist_ok=True)


def sc(v):
    return int(round(v * S))


def lerp(a, b, t):
    return tuple(int(round(a + (b - a) * t)) for a, b in zip(a, b))


def vgrad(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (1, h))
    px = img.load()
    for y in range(h):
        px[0, y] = lerp(top, bottom, y / max(1, h - 1))
    return img.resize((w, h), Image.BILINEAR)


def rounded_mask(size, box, radius):
    m = Image.new("L", size, 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle(box, radius=radius, fill=255)
    return m


def paste_grad(base, box, radius, top, bottom):
    """在 base 上贴一块竖直渐变圆角矩形"""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    g = vgrad((w, h), top, bottom)
    m = rounded_mask((w, h), (0, 0, w - 1, h - 1), radius)
    base.paste(g, (x0, y0), m)


canvas = Image.new("RGBA", (W, W), (0, 0, 0, 0))

# ---------- 1. 圆角方形底 ----------
bg_shape = Image.new("L", (W, W), 0)
ImageDraw.Draw(bg_shape).rounded_rectangle(
    (sc(40), sc(40), sc(984), sc(984)), radius=sc(225), fill=255
)

bg = vgrad((W, W), (44, 58, 84), (14, 20, 34)).convert("RGBA")

# 背后的暖光
glow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
gd = ImageDraw.Draw(glow)
gd.ellipse((sc(230), sc(300), sc(794), sc(720)), fill=(255, 132, 84, 42))
glow = glow.filter(ImageFilter.GaussianBlur(sc(70)))
bg = Image.alpha_composite(bg, glow)

canvas.paste(bg, (0, 0), bg_shape)

# 顶部薄薄一层高光，让底不那么平
top_light = Image.new("RGBA", (W, W), (0, 0, 0, 0))
ImageDraw.Draw(top_light).ellipse(
    (sc(60), sc(-320), sc(964), sc(430)), fill=(255, 255, 255, 26)
)
top_light = top_light.filter(ImageFilter.GaussianBlur(sc(24)))
canvas = Image.alpha_composite(canvas, Image.composite(top_light, Image.new("RGBA", (W, W), (0, 0, 0, 0)), bg_shape))

d = ImageDraw.Draw(canvas)

# ---------- 2. 地面投影 ----------
shadow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
ImageDraw.Draw(shadow).ellipse((sc(196), sc(742), sc(828), sc(838)), fill=(6, 9, 16, 150))
shadow = shadow.filter(ImageFilter.GaussianBlur(sc(22)))
canvas = Image.alpha_composite(canvas, shadow)
d = ImageDraw.Draw(canvas)

# ---------- 3. 提手（在箱体后面，先画） ----------
HANDLE = (33, 36, 44)
HANDLE_HI = (86, 92, 104)
# 半圆环
d.arc((sc(356), sc(300), sc(668), sc(524)), start=180, end=360, fill=HANDLE, width=sc(36))
d.arc((sc(356), sc(300), sc(668), sc(524)), start=186, end=300, fill=HANDLE_HI, width=sc(9))
# 两条腿落到底座
d.rounded_rectangle((sc(356), sc(400), sc(392), sc(492)), radius=sc(16), fill=HANDLE)
d.rounded_rectangle((sc(632), sc(400), sc(668), sc(492)), radius=sc(16), fill=HANDLE)

# ---------- 4. 箱身 ----------
BODY_TOP = (216, 60, 50)
BODY_BOT = (146, 28, 24)
BODY = (sc(266), sc(572), sc(758), sc(778))
paste_grad(canvas, BODY, sc(20), BODY_TOP, BODY_BOT)
d = ImageDraw.Draw(canvas)

# 箱身底部暗边
d.rounded_rectangle(
    (sc(266), sc(748), sc(758), sc(778)), radius=sc(16), fill=(108, 18, 16)
)

# 箱身左右轻压筋（很淡，避免看成白绳子）
for x in (sc(266), sc(758)):
    d.line((x, sc(620), x, sc(740)), fill=(255, 255, 255, 12), width=sc(4))

# 箱身描边
d.rounded_rectangle(BODY, radius=sc(20), outline=(96, 16, 14, 160), width=sc(4))

# ---------- 5. 箱盖 ----------
LID_TOP = (240, 80, 66)
LID_BOT = (184, 42, 34)
LID = (sc(240), sc(470), sc(784), sc(588))
paste_grad(canvas, LID, sc(20), LID_TOP, LID_BOT)
d = ImageDraw.Draw(canvas)

# 盖子顶面亮条
d.rounded_rectangle(
    (sc(262), sc(482), sc(762), sc(496)), radius=sc(7), fill=(255, 178, 160, 210)
)
# 盖子与箱身的分缝
d.rounded_rectangle((sc(240), sc(580), sc(784), sc(592)), radius=sc(6), fill=(112, 20, 18))
# 盖子描边
d.rounded_rectangle(LID, radius=sc(20), outline=(96, 16, 14, 160), width=sc(4))

# 两侧锁扣（扣在盖沿上）
for cx in (sc(300), sc(724)):
    d.rounded_rectangle(
        (cx - sc(23), sc(552), cx + sc(23), sc(604)), radius=sc(8),
        fill=(198, 204, 214),
    )
    d.rounded_rectangle(
        (cx - sc(23), sc(552), cx + sc(23), sc(568)), radius=sc(8),
        fill=(238, 242, 248),
    )
    d.rounded_rectangle(
        (cx - sc(13), sc(572), cx + sc(13), sc(584)), radius=sc(5),
        fill=(90, 96, 108),
    )

# ---------- 6. 中央锁扣 ----------
LK = (sc(464), sc(540), sc(560), sc(622))
paste_grad(canvas, LK, sc(12), (236, 240, 245), (162, 170, 182))
d = ImageDraw.Draw(canvas)
d.rounded_rectangle(LK, radius=sc(12), outline=(120, 128, 140), width=sc(3))
# 锁眼
d.ellipse((sc(497), sc(566), sc(527), sc(596)), fill=(58, 62, 70))
d.polygon(
    [(sc(505), sc(588)), (sc(519), sc(588)), (sc(523), sc(610)), (sc(501), sc(610))],
    fill=(58, 62, 70),
)
d.arc((sc(497), sc(566), sc(527), sc(596)), start=200, end=340, fill=(255, 255, 255, 70), width=sc(3))

# ---------- 7. 箱脚 ----------
d.rounded_rectangle((sc(292), sc(772), sc(372), sc(792)), radius=sc(8), fill=(38, 40, 48))
d.rounded_rectangle((sc(652), sc(772), sc(732), sc(792)), radius=sc(8), fill=(38, 40, 48))

# ---------- 8. 导出 ----------
final = canvas

master = final.resize((1024, 1024), Image.LANCZOS)
master.save(os.path.join(OUT, "icon-1024.png"))

sizes = [16, 24, 32, 48, 64, 72, 96, 108, 128, 144, 152, 167, 180, 192, 256, 384, 512]
for s in sizes:
    master.resize((s, s), Image.LANCZOS).save(os.path.join(OUT, f"icon-{s}.png"))

ico_sizes = [(256, 256), (128, 128), (64, 64), (48, 48), (32, 32), (16, 16)]
master.save(os.path.join(OUT, "SmartToolbox.ico"), format="ICO", sizes=ico_sizes)

print("已生成 icons/out：", len(os.listdir(OUT)), "个文件")

# ---------- 9. --deploy：直接铺到两端目录 ----------
if "--deploy" in sys.argv:
    import shutil

    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


    def put(src, dst):
        dst = os.path.join(root, dst)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(OUT, src), dst)


    # 公共图标
    for name in ("icon-1024.png", "icon-512.png", "icon-256.png", "icon-48.png"):
        put(name, os.path.join("assets", "icon", name))

    # 电脑端
    put("SmartToolbox.ico", os.path.join("pc", "assets", "icon", "SmartToolbox.ico"))
    put("icon-256.png", os.path.join("pc", "assets", "icon", "SmartToolbox-256.png"))
    put("icon-512.png", os.path.join("pc", "assets", "icon", "SmartToolbox-512.png"))

    # 手机端
    for folder, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        put(f"icon-{px}.png", os.path.join("mobile", "assets", "icon", f"mipmap-{folder}", "ic_launcher.png"))
    put("icon-512.png", os.path.join("mobile", "assets", "icon", "ic_launcher-playstore.png"))

    print("已铺到 assets/icon、pc/assets/icon、mobile/assets/icon")
