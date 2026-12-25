# -*- coding: utf-8 -*-
"""把界面画成图：深蓝底 + 标题 + 按钮网格 + 底部毛玻璃欄 + 侧边抽屉。

手机端是 Kotlin 在 Canvas 上一笔一笔画的，电脑端这边用同几何、同配色在 PIL 上画，
好处是底部欄能做真的模糊（把身后的内容糊掉再叠白色），效果和手机一致。
所有坐标都用 dp 写，乘以 density 得到像素。
"""

import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from . import theme as T


def _font(bold, size):
    path = None
    for p in (T.FONT_CANDIDATES_BOLD if bold else T.FONT_CANDIDATES_REG):
        if os.path.exists(p):
            path = p
            break
    if path is None:
        return ImageFont.load_default()
    return ImageFont.truetype(path, int(size))


def _hex(c):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


class Canvas(object):
    """简单包装：dp 坐标 + 圆角 + 文字，画的东西跟手机端那套一模一样。"""

    def __init__(self, img, dens):
        self.img = img
        self.d = dens
        self.draw = ImageDraw.Draw(img)

    def px(self, v):
        return v * self.d

    def round(self, box, radius, fill=None, outline=None, width=1):
        self.draw.rounded_rectangle(
            [int(v) for v in box], radius=max(1, int(radius)),
            fill=fill, outline=outline, width=int(max(1, width))
        )

    def arc(self, box, start, end, fill, width=1):
        self.draw.arc([int(v) for v in box], start, end, fill=fill, width=int(max(1, width)))

    def line(self, x1, y1, x2, y2, fill, width=1):
        self.draw.line([x1, y1, x2, y2], fill=fill, width=int(max(1, width)))

    def text(self, xy, s, size, fill, bold=False, anchor="la", spacing=0):
        f = _font(bold, size)
        if spacing <= 0:
            self.draw.text(xy, s, font=f, fill=fill, anchor=anchor)
            return
        # 手动字距
        total = sum(self.draw.textlength(ch, font=f) + spacing for ch in s)
        x, y = xy
        if anchor.startswith("m"):
            x -= total / 2
        for ch in s:
            self.draw.text((x, y), ch, font=f, fill=fill, anchor="l" + anchor[1:])
            x += self.draw.textlength(ch, font=f) + spacing

    def tw(self, s, size, bold=False):
        return self.draw.textlength(s, font=_font(bold, size))


# ---------------- 板块 ----------------
# 条目：(显示的字, 点了干什么)。name 为 None 就是还没做的占位按钮，字固定「未完成」。
TODO = "未完成"

HOME_ENTRIES = [
    ("传文件", "feat:transfer"),
    ("投屏", "feat:screen"),
    ("遥控", "feat:remote"),
    ("绑定设备", "feat:pair"),
    ("格式转换", "feat:conv"),
    ("连接记录", "feat:log"),
]

PAGES = [
    # key, 标题, 说明, 提示, 条目, 有没有抽屉入口
    ("home", "首页", "智能工具箱 · 让功能变为免费", "传文件 / 投屏 / 遥控都是双向的，左上角三道杠拉侧边欄",
     HOME_ENTRIES, True),
    ("tools", "工具", "文件整理、转换、提取……都会放在这里", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 6, False),
    ("history", "记录", "做过的每一件事都会按时间排在这里", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 4, False),
    ("mine", "我的", "设置、署名、外接组件，后面都放这一页", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 3, False),
]

TABS = [("首页", 0), ("工具", 1), ("记录", 2), ("我的", 3)]


def _page_bg(cv, w, h):
    cv.draw.rectangle([0, 0, w, h], fill=T.BG)
    # 右上角一层很淡的红光，别让整屏死黑
    glow = Image.new("RGBA", (int(w), int(h * 0.6)), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    cx, cy, r = w * 0.85, -h * 0.15, h * 0.55
    steps = 26
    for i in range(steps, 0, -1):
        k = i / float(steps)
        rr = r * k
        alpha = int(28 * (1 - k) ** 1.6) + 1
        gd.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=(200, 51, 43, alpha))
    glow = glow.filter(ImageFilter.GaussianBlur(r * 0.18))
    cv.img.paste(glow, (0, 0), glow)


def render(width, height, dens, page_index, drawer_open=False, drawer_shift=0.0):
    """返回 (PIL.Image, hits)，hits 是 [(名称, (x0,y0,x1,y1))]，给点击用。"""
    img = Image.new("RGB", (int(width), int(height)), _hex(T.BG))
    cv = Canvas(img, dens)
    w, h = width, height
    hits = []

    key, title, subtitle, hint, entries, has_drawer = PAGES[page_index]
    _page_bg(cv, w, h)

    pad = cv.px(T.PAGE_PAD)
    title_x = pad + (cv.px(52) if has_drawer else 0)
    cv.text((title_x, cv.px(42)), title, cv.px(26), T.TEXT, bold=True)
    cv.text((pad, cv.px(80)), subtitle, cv.px(12.5), T.SUB)
    cv.text((pad, cv.px(100)), hint, cv.px(11), T.MUTED)
    cv.text((pad, cv.px(136)), "功能入口", cv.px(11), "#7C89A0", bold=True, spacing=cv.px(1.4))

    # 抽屉入口：只有首页有
    if has_drawer:
        box = (pad, cv.px(30), pad + cv.px(44), cv.px(74))
        cv.round(box, cv.px(14), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
        cx = (box[0] + box[2]) / 2
        cy = (box[1] + box[3]) / 2
        for i in (-1, 0, 1):
            y = cy + i * cv.px(5.5)
            cv.line(cx - cv.px(8), y, cx + cv.px(8), y, T.TEXT, cv.px(1.8))
        hits.append(("drawer", box))

    # 按钮网格：屏幕宽就多放几列
    cols = 2 if width / dens < 460 else 3
    gap = cv.px(T.BTN_GAP)
    btn_w = (w - pad * 2 - gap * (cols - 1)) / cols
    btn_h = cv.px(T.BTN_H)
    y0 = cv.px(150)
    for i, (label, target) in enumerate(entries):
        col = i % cols
        row = i // cols
        x = pad + col * (btn_w + gap)
        y = y0 + row * (btn_h + gap)
        box = (x, y, x + btn_w, y + btn_h)
        cv.round(box, cv.px(T.BTN_RADIUS), fill=T.CARD, outline=T.STROKE, width=cv.px(1.5))
        # 左边主题红竖条
        bar_w = cv.px(4)
        bar_h = cv.px(26)
        cx0 = x + cv.px(16)
        cv.round((cx0, y + (btn_h - bar_h) / 2, cx0 + bar_w, y + (btn_h + bar_h) / 2),
                 bar_w / 2, fill=T.ACCENT)
        # 中间的字：没做的统一「未完成」，能用的写功能名
        tw = cv.tw(label, cv.px(15), True)
        cv.text((x + (btn_w - tw) / 2 + cv.px(6), y + btn_h / 2), label,
                cv.px(15), T.TEXT, bold=True, anchor="lm")
        # 右下角小箭头
        ax, ay = x + btn_w - cv.px(26), y + btn_h / 2
        cv.line(ax - cv.px(4), ay - cv.px(5), ax + cv.px(1.5), ay, T.SUB, cv.px(1.8))
        cv.line(ax + cv.px(1.5), ay, ax - cv.px(4), ay + cv.px(5), T.SUB, cv.px(1.8))
        hits.append((target or "btn", box))

    # ---------------- 底部毛玻璃欄 ----------------
    bar_h = cv.px(T.BAR_H)
    bar_top = h - cv.px(T.BAR_MARGIN) - bar_h
    bar_box = (cv.px(T.BAR_MARGIN), bar_top, w - cv.px(T.BAR_MARGIN), h - cv.px(T.BAR_MARGIN))

    # 把身后那一条内容真的模糊掉，再叠白色，就是毛玻璃
    strip = img.crop((0, int(bar_top), w, h)).filter(ImageFilter.GaussianBlur(cv.px(9)))
    img.paste(strip, (0, int(bar_top)))

    # 半透明白 + 上深下浅
    glass = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glass)
    gd.rounded_rectangle(
        [bar_box[0], bar_box[1], bar_box[2], bar_box[3]],
        radius=int(cv.px(T.BAR_RADIUS)), fill=(255, 255, 255, 30)
    )
    img.paste(glass, (0, 0), glass)

    cv.round(bar_box, cv.px(T.BAR_RADIUS), outline="#3A4459", width=cv.px(1))
    cv.line(bar_box[0] + cv.px(T.BAR_RADIUS), bar_box[1] + 0.5,
            bar_box[2] - cv.px(T.BAR_RADIUS), bar_box[1] + 0.5, "#6E7A90", cv.px(1))

    slot = (bar_box[2] - bar_box[0]) / len(TABS)
    for i, (label, icon) in enumerate(TABS):
        cx = bar_box[0] + slot * i + slot / 2
        sel = (i == page_index)
        if sel:
            pw, ph = cv.px(68), cv.px(46)
            cv.round((cx - pw / 2, bar_box[1] + cv.px(10),
                      cx + pw / 2, bar_box[1] + cv.px(10) + ph), ph / 2, fill=T.ACCENT_SOFT)
        color = T.TEXT if sel else T.SUB
        _icon(cv, icon, cx, bar_box[1] + cv.px(10) + cv.px(23), color, sel)
        cv.text((cx, bar_box[3] - cv.px(18)), label, cv.px(11), color, bold=sel, anchor="mm")
        hits.append(("tab%d" % i, (bar_box[0] + slot * i, bar_box[1],
                                   bar_box[0] + slot * (i + 1), bar_box[3])))

    # ---------------- 抽屉 ----------------
    if drawer_open:
        # 遮罩
        scrim = Image.new("RGBA", (w, h), (0, 0, 0, int(190 * min(1.0, drawer_shift))))
        img.paste(scrim, (0, 0), scrim)
        pw = min(w * 0.78, cv.px(300))
        off = -pw * (1 - drawer_shift)
        panel = Image.new("RGBA", (int(pw), h), (0, 0, 0, 0))
        pd = ImageDraw.Draw(panel)
        pd.rounded_rectangle([0, 0, pw, h], radius=int(cv.px(26)), fill=_hex("#1A2537") + (255,))
        pd.rectangle([0, 0, cv.px(26), h], fill=_hex("#1A2537") + (255,))
        panel = panel.crop((0, 0, int(pw), h))
        img.paste(panel.convert("RGB"), (int(off), 0), panel)
        cv = Canvas(img, dens)

        cv.line(off + pw - cv.px(1), cv.px(2), off + pw - cv.px(1), h - cv.px(2),
                "#39445C", cv.px(1))
        px0 = off + pad

        # 顶上一个小的工具箱徒标（跟应用图标同一只箱子）
        bx, by, bs = px0, cv.px(34), cv.px(44)
        cv.round((bx, by, bx + bs, by + bs), cv.px(12), fill=T.ACCENT)
        hw = bs * 0.30
        cv.round((bx + bs / 2 - hw, by + bs * 0.30, bx + bs / 2 + hw, by + bs * 0.62),
                 cv.px(3), outline="#FFFFFF", width=cv.px(2))
        cv.round((bx + bs * 0.18, by + bs * 0.52, bx + bs * 0.82, by + bs * 0.78),
                 cv.px(3), fill="#FFFFFF")

        cv.text((px0 + bs + cv.px(12), cv.px(46)), "智能工具箱", cv.px(19), T.TEXT, bold=True)
        cv.text((px0 + bs + cv.px(12), cv.px(70)), "v1.0.0 · 未完成版", cv.px(11), T.SUB)
        cv.line(px0, cv.px(94), off + pw - pad, cv.px(94), T.STROKE, cv.px(1))

        cv.text((px0, cv.px(114)), "全部功能", cv.px(11), "#7C89A0", bold=True, spacing=cv.px(1.4))
        y = cv.px(130)
        row_h = cv.px(56)
        gap = cv.px(10)
        card_h = cv.px(110)
        card_top = h - cv.px(40) - card_h
        # 窗口矮的时候自动少放几行，别让行被卡片压住
        fit = int((card_top - cv.px(16) - y) // (row_h + gap))
        rows = max(1, min(4, fit))
        for i in range(rows):
            box = (px0, y, off + pw - pad, y + row_h)
            cv.round(box, cv.px(14), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
            cv.round((box[0] + cv.px(17), box[1] + row_h / 2 - cv.px(3),
                      box[0] + cv.px(23), box[1] + row_h / 2 + cv.px(3)), cv.px(3), fill=T.ACCENT)
            cv.text((box[0] + cv.px(34), box[1] + row_h / 2), "未完成",
                    cv.px(14), T.TEXT, bold=True, anchor="lm")
            ax = box[2] - cv.px(22)
            ay = box[1] + row_h / 2
            cv.line(ax - cv.px(4), ay - cv.px(5), ax + cv.px(1.5), ay, T.SUB, cv.px(1.8))
            cv.line(ax + cv.px(1.5), ay, ax - cv.px(4), ay + cv.px(5), T.SUB, cv.px(1.8))
            hits.append(("row%d" % i, box))
            y += row_h + gap

        # 底部一张说明卡（地方够才画）
        if card_top > y + cv.px(6):
            card = (px0, card_top, off + pw - pad, h - cv.px(40))
            cv.round(card, cv.px(16), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
            cv.text((card[0] + cv.px(16), card[1] + cv.px(24)), "让功能变为免费",
                    cv.px(13), T.TEXT, bold=True)
            cv.text((card[0] + cv.px(16), card[1] + cv.px(46)),
                    "这一版所有入口都还是占位，", cv.px(11), T.SUB)
            cv.text((card[0] + cv.px(16), card[1] + cv.px(64)),
                    "点开后会陆续接上真功能。", cv.px(11), T.SUB)

    return img, hits


def _icon(cv, kind, cx, cy, color, sel):
    s = cv.px(8.5)
    lw = cv.px(2.1 if sel else 1.8)
    if kind == 0:      # 首页：屋顶 + 身子
        cv.line(cx - s, cy - s * 0.1, cx, cy - s, color, lw)
        cv.line(cx, cy - s, cx + s, cy - s * 0.1, color, lw)
        cv.round((cx - s * 0.62, cy - s * 0.05, cx + s * 0.62, cy + s),
                 cv.px(2), outline=color, width=lw)
    elif kind == 1:    # 工具：四个小格子
        for ox in (-1, 1):
            for oy in (-1, 1):
                cv.round((cx + ox * s * 0.42 - s * 0.32, cy + oy * s * 0.42 - s * 0.32,
                          cx + ox * s * 0.42 + s * 0.32, cy + oy * s * 0.42 + s * 0.32),
                         cv.px(2), outline=color, width=lw)
    elif kind == 2:    # 记录：时钟
        cv.draw.ellipse([cx - s * 0.85, cy - s * 0.85, cx + s * 0.85, cy + s * 0.85],
                        outline=color, width=int(max(1, lw)))
        cv.line(cx, cy, cx, cy - s * 0.45, color, lw)
        cv.line(cx, cy, cx + s * 0.42, cy + s * 0.16, color, lw)
    else:              # 我的：头 + 肩膀
        cv.draw.ellipse([cx - s * 0.38, cy - s * 0.73, cx + s * 0.38, cy + s * 0.03],
                        outline=color, width=int(max(1, lw)))
        cv.arc([cx - s * 0.72, cy + s * 0.05, cx + s * 0.72, cy + s * 1.5],
               200, 340, fill=color, width=int(max(1, lw)))
