# -*- coding: utf-8 -*-
"""把界面画成图：深蓝底 + 标题 + 按钮网格 + 底部毛玻璃栏 + 侧边抽屉。

坐标全部用 dp，乘 density 得像素。底部那条栏是真模糊（把身后的内容糊掉再叠白），
跟手机端 App 里看到的效果一致。
"""

import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from . import theme as T

TODO = "未完成"

# 电脑端所有功能收进一个面板：首页只有这一张卡，点开就是多页签的面板
HOME_ENTRIES = [
    ("功能面板", "feat:panel"),
]

# 抽屉里的条目：第一条是真的（音为有你），其余还是占位
DRAWER_ROWS = [("音为有你", "row:sound")] + [(TODO, None)] * 3

PAGES = [
    # key, 标题, 说明, 提示, 条目, 有没有抽屉入口
    ("home", "首页", "智能工具箱 · 让功能变为免费",
     "电脑功能都在「功能面板」里：互联 / 超级下载 / 传文件 / 投屏 / 遥控 / 记录，左上角三道杠拉抽屉",
     HOME_ENTRIES, True),
    ("tools", "工具", "文件整理、转换、提取……都会放在这里", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 6, False),
    ("history", "记录", "做过的每一件事都会按时间排在这里", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 4, False),
    ("mine", "我的", "设置、署名、外接组件，后面都放这一页", "这一版的按钮统一显示「未完成」",
     [(TODO, None)] * 3, False),
]

TABS = [("首页", 0), ("工具", 1), ("记录", 2), ("我的", 3)]


def _font(bold, size):
    for p in (T.FONT_CANDIDATES_BOLD if bold else T.FONT_CANDIDATES_REG):
        if os.path.exists(p):
            return ImageFont.truetype(p, int(size))
    return ImageFont.load_default()


def _hex(c):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


class Canvas(object):
    """dp 坐标 + 圆角 + 文字的小包装，画法跟手机端那套一一对应。"""

    def __init__(self, img, dens):
        self.img = img
        self.d = dens
        self.draw = ImageDraw.Draw(img)

    def px(self, v):
        return v * self.d

    def round(self, box, radius, fill=None, outline=None, width=1):
        self.draw.rounded_rectangle([int(v) for v in box], radius=max(1, int(radius)),
                                    fill=fill, outline=outline, width=int(max(1, width)))

    def arc(self, box, start, end, fill, width=1):
        self.draw.arc([int(v) for v in box], start, end, fill=fill, width=int(max(1, width)))

    def line(self, x1, y1, x2, y2, fill, width=1):
        self.draw.line([x1, y1, x2, y2], fill=fill, width=int(max(1, width)))

    def text(self, xy, s, size, fill, bold=False, anchor="la", spacing=0):
        f = _font(bold, size)
        if spacing <= 0:
            self.draw.text(xy, s, font=f, fill=fill, anchor=anchor)
            return
        total = sum(self.draw.textlength(ch, font=f) + spacing for ch in s)
        x, y = xy
        if anchor.startswith("m"):
            x -= total / 2
        for ch in s:
            self.draw.text((x, y), ch, font=f, fill=fill, anchor="l" + anchor[1:])
            x += self.draw.textlength(ch, font=f) + spacing

    def tw(self, s, size, bold=False):
        return self.draw.textlength(s, font=_font(bold, size))


def _page_bg(cv, w, h):
    cv.draw.rectangle([0, 0, w, h], fill=T.BG)
    glow = Image.new("RGBA", (int(w), int(h * 0.6)), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    cx, cy, r = w * 0.85, -h * 0.15, h * 0.55
    for i in range(26, 0, -1):
        k = i / 26.0
        rr = r * k
        gd.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=(200, 51, 43, int(28 * (1 - k) ** 1.6) + 1))
    glow = glow.filter(ImageFilter.GaussianBlur(r * 0.18))
    cv.img.paste(glow, (0, 0), glow)


def render(width, height, dens, page_index, drawer_open=False, drawer_shift=0.0):
    """返回 (PIL.Image, hits)；hits 是 [(名称, (x0,y0,x1,y1))]，给点击命中用。"""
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
    cv.text((pad, cv.px(140)), "功能入口", cv.px(11), "#7C89A0", bold=True, spacing=cv.px(1.4))

    if has_drawer:
        box = (pad, cv.px(30), pad + cv.px(44), cv.px(74))
        cv.round(box, cv.px(14), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
        cx = (box[0] + box[2]) / 2
        cy = (box[1] + box[3]) / 2
        for i in (-1, 0, 1):
            y = cy + i * cv.px(5.5)
            cv.line(cx - cv.px(8), y, cx + cv.px(8), y, T.TEXT, cv.px(1.8))
        hits.append(("drawer", box))

    # 一张卡就铺满整行；多张卡按屏幕宽度分 2~3 列
    single = (len(entries) == 1)
    cols = 1 if single else (2 if width / dens < 460 else 3)
    gap = cv.px(T.BTN_GAP)
    btn_w = (w - pad * 2 - gap * (cols - 1)) / cols
    btn_h = cv.px(T.BTN_H) * (1.45 if single else 1.0)
    y0 = cv.px(158)
    for i, (label, target) in enumerate(entries):
        col = i % cols
        row = i // cols
        x = pad + col * (btn_w + gap)
        y = y0 + row * (btn_h + gap)
        box = (x, y, x + btn_w, y + btn_h)
        cv.round(box, cv.px(T.BTN_RADIUS), fill=T.CARD, outline=T.STROKE, width=cv.px(1.5))
        bar_w, bar_h = cv.px(4), cv.px(26)
        cx0 = x + cv.px(16)
        cv.round((cx0, y + (btn_h - bar_h) / 2, cx0 + bar_w, y + (btn_h + bar_h) / 2),
                 bar_w / 2, fill=T.ACCENT)
        if single:
            # 大卡：标题一行，下面一行把里面有什么说清楚
            lx = x + cv.px(38)
            cv.text((lx, y + cv.px(30)), label, cv.px(20), T.TEXT, bold=True, anchor="lm")
            cv.text((lx, y + btn_h - cv.px(26)),
                    "互联（两种绑定）· 超级下载 · 传文件 · 投屏 · 遥控 · 连接记录",
                    cv.px(11.5), T.SUB, anchor="lm")
        else:
            tw = cv.tw(label, cv.px(15), True)
            cv.text((x + (btn_w - tw) / 2 + cv.px(6), y + btn_h / 2), label,
                    cv.px(15), T.TEXT, bold=True, anchor="lm")
        ax, ay = x + btn_w - cv.px(26), y + btn_h / 2
        cv.line(ax - cv.px(4), ay - cv.px(5), ax + cv.px(1.5), ay, T.SUB, cv.px(1.8))
        cv.line(ax + cv.px(1.5), ay, ax - cv.px(4), ay + cv.px(5), T.SUB, cv.px(1.8))
        hits.append((target or "btn", box))

    # ---------------- 底部毛玻璃栏 ----------------
    bar_h = cv.px(T.BAR_H)
    bar_top = h - cv.px(T.BAR_MARGIN) - bar_h
    bar_box = (cv.px(T.BAR_MARGIN), bar_top, w - cv.px(T.BAR_MARGIN), h - cv.px(T.BAR_MARGIN))

    strip = img.crop((0, int(bar_top), w, h)).filter(ImageFilter.GaussianBlur(cv.px(9)))
    img.paste(strip, (0, int(bar_top)))

    glass = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glass)
    gd.rounded_rectangle([bar_box[0], bar_box[1], bar_box[2], bar_box[3]],
                         radius=int(cv.px(T.BAR_RADIUS)), fill=(255, 255, 255, 30))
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
            cv.round((cx - pw / 2, bar_box[1] + cv.px(10), cx + pw / 2,
                      bar_box[1] + cv.px(10) + ph), ph / 2, fill=T.ACCENT_SOFT)
        color = T.TEXT if sel else T.SUB
        _icon(cv, icon, cx, bar_box[1] + cv.px(33), color, sel)
        cv.text((cx, bar_box[3] - cv.px(18)), label, cv.px(11), color, bold=sel, anchor="mm")
        hits.append(("tab%d" % i, (bar_box[0] + slot * i, bar_box[1],
                                   bar_box[0] + slot * (i + 1), bar_box[3])))

    # ---------------- 抽屉 ----------------
    if drawer_open:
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

        cv.line(off + pw - cv.px(1), cv.px(2), off + pw - cv.px(1), h - cv.px(2), "#39445C", cv.px(1))
        px0 = off + pad

        bx, by, bs = px0, cv.px(34), cv.px(44)
        cv.round((bx, by, bx + bs, by + bs), cv.px(12), fill=T.ACCENT)
        hw = bs * 0.30
        cv.round((bx + bs / 2 - hw, by + bs * 0.30, bx + bs / 2 + hw, by + bs * 0.62),
                 cv.px(3), outline="#FFFFFF", width=cv.px(2))
        cv.round((bx + bs * 0.18, by + bs * 0.52, bx + bs * 0.82, by + bs * 0.78),
                 cv.px(3), fill="#FFFFFF")

        cv.text((px0 + bs + cv.px(12), cv.px(46)), "智能工具箱", cv.px(19), T.TEXT, bold=True)
        cv.text((px0 + bs + cv.px(12), cv.px(70)), "v0.1.0 · 面板版", cv.px(11), T.SUB)
        cv.line(px0, cv.px(94), off + pw - pad, cv.px(94), T.STROKE, cv.px(1))

        cv.text((px0, cv.px(114)), "全部功能", cv.px(11), "#7C89A0", bold=True, spacing=cv.px(1.4))
        y = cv.px(130)
        row_h = cv.px(56)
        gap2 = cv.px(10)
        card_h = cv.px(110)
        card_top = h - cv.px(40) - card_h
        rows = max(1, min(len(DRAWER_ROWS), int((card_top - cv.px(16) - y) // (row_h + gap2))))
        for i in range(rows):
            label, target = DRAWER_ROWS[i]
            box = (px0, y, off + pw - pad, y + row_h)
            cv.round(box, cv.px(14), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
            cv.round((box[0] + cv.px(17), box[1] + row_h / 2 - cv.px(3),
                      box[0] + cv.px(23), box[1] + row_h / 2 + cv.px(3)), cv.px(3), fill=T.ACCENT)
            cv.text((box[0] + cv.px(34), box[1] + row_h / 2), label,
                    cv.px(14), T.TEXT if target else T.SUB, bold=True, anchor="lm")
            ax, ay = box[2] - cv.px(22), box[1] + row_h / 2
            cv.line(ax - cv.px(4), ay - cv.px(5), ax + cv.px(1.5), ay, T.SUB, cv.px(1.8))
            cv.line(ax + cv.px(1.5), ay, ax - cv.px(4), ay + cv.px(5), T.SUB, cv.px(1.8))
            hits.append((target or ("row%d" % i), box))
            y += row_h + gap2

        if card_top > y + cv.px(6):
            card = (px0, card_top, off + pw - pad, h - cv.px(40))
            cv.round(card, cv.px(16), fill=T.CARD, outline=T.STROKE, width=cv.px(1))
            cv.text((card[0] + cv.px(16), card[1] + cv.px(24)), "让功能变为免费",
                    cv.px(13), T.TEXT, bold=True)
            cv.text((card[0] + cv.px(16), card[1] + cv.px(46)), "互传、投屏、遥控、超级下载都接上了，",
                    cv.px(11), T.SUB)
            cv.text((card[0] + cv.px(16), card[1] + cv.px(64)), "「音为有你」在抽屉第一条。", cv.px(11), T.SUB)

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
