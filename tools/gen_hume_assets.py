# -*- coding: utf-8 -*-
"""程序化生成本次休谟系统更新的 16x16 像素贴图（无第三方素材）。

产物：
  assets/scpmod/textures/item/beryllium_bronze.png
  assets/scpmod/textures/block/scranton_anchor_{bronze,top,screen}.png
  assets/scpmod/textures/block/hume_detector_{side,top,bottom}.png
  docs/hume_assets_preview.png（8 倍放大预览，便于人工检查）

用法：python tools/gen_hume_assets.py
依赖：Pillow
"""
from __future__ import annotations

import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "scpmod", "textures")
DOCS = os.path.join(ROOT, "docs")

# 铍青铜调色板（暖铜色 + 偏黄的高光）
BRONZE = (176, 141, 87)
BRONZE_LIGHT = (214, 180, 116)
BRONZE_HI = (240, 217, 140)
BRONZE_MID = (168, 128, 64)
BRONZE_DARK = (126, 98, 52)
BRONZE_DEEP = (94, 74, 38)
OUTLINE = (66, 52, 28)

# 设备深色钢壳
STEEL = (66, 72, 80)
STEEL_LIGHT = (94, 102, 112)
STEEL_DARK = (44, 48, 54)
STEEL_DEEP = (28, 31, 36)

# 屏幕/仪表
SCREEN_BG = (6, 20, 24)
SCREEN_EDGE = (14, 40, 44)
CYAN = (110, 224, 232)
CYAN_DIM = (52, 130, 140)
AMBER = (255, 196, 92)
RED = (220, 74, 60)
BLUE = (72, 120, 232)


def img():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(color, factor):
    return tuple(clamp(c * factor) for c in color[:3]) + (255,)


def px(im, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((x, y), color if len(color) == 4 else color + (255,))


def gradient_plate(im, top_left=BRONZE_MID, bottom_right=BRONZE_DARK, seed=1):
    rnd = random.Random(seed)
    for y in range(16):
        for x in range(16):
            t = (x + y) / 30.0
            c = tuple(clamp(top_left[i] * (1 - t) + bottom_right[i] * t) for i in range(3))
            jitter = rnd.randint(-5, 5)
            c = tuple(clamp(v + jitter) for v in c)
            px(im, x, y, c)


def frame(im, light=BRONZE_LIGHT, dark=BRONZE_DEEP):
    for i in range(16):
        px(im, i, 0, dark)
        px(im, i, 15, dark)
        px(im, 0, i, dark)
        px(im, 15, i, dark)
    for i in range(1, 15):
        px(im, i, 1, light)
        px(im, 1, i, light)
        px(im, i, 14, dark)
        px(im, 14, i, dark)


def rivet(im, x, y, light=BRONZE_HI, dark=BRONZE_DEEP):
    px(im, x, y, light)
    px(im, x + 1, y, shade(light, 0.92))
    px(im, x, y + 1, dark)
    px(im, x + 1, y + 1, dark)


def make_berryllium_ingot():
    im = img()
    # 锭体：上窄下宽的梯形，带顶面高光与底面阴影
    for y in range(4, 12):
        if y == 4:
            x0, x1 = 5, 11
        elif y == 5:
            x0, x1 = 4, 12
        elif y <= 9:
            x0, x1 = 3, 13
        elif y == 10:
            x0, x1 = 2, 13
        else:
            x0, x1 = 3, 12
        for x in range(x0, x1 + 1):
            if y <= 5:
                c = BRONZE_HI if y == 4 else BRONZE_LIGHT
            elif y == 6:
                c = BRONZE_LIGHT if (x + y) % 5 else BRONZE_MID
            elif y <= 9:
                c = BRONZE_MID if (x % 3) else BRONZE
            elif y == 10:
                c = BRONZE_DARK
            else:
                c = BRONZE_DEEP
            px(im, x, y, c)
    # 轮廓
    for x in range(5, 12):
        px(im, x, 3, OUTLINE)
    for x in range(4, 13):
        px(im, x, 12, OUTLINE)
    for y in range(4, 12):
        px(im, 2 if y >= 10 else 3 if y >= 6 else 4 if y == 5 else 5, y, OUTLINE)
        px(im, 13 if y >= 10 else 13 if y >= 5 else 12, y, OUTLINE)
    for x in range(3, 13):
        px(im, x, 13, OUTLINE) if 3 <= x <= 12 else None
    # 顶面斜向高光与一点反光
    for x in range(6, 11):
        px(im, x, 5, BRONZE_HI)
    px(im, 5, 6, BRONZE_HI)
    px(im, 11, 8, shade(BRONZE_LIGHT, 0.9))
    px(im, 4, 9, shade(BRONZE, 0.85))
    return im


def make_anchor_bronze():
    im = img()
    gradient_plate(im, BRONZE, BRONZE_DARK, seed=11)
    frame(im)
    # 细内框
    for x in range(2, 14):
        px(im, x, 2, BRONZE_LIGHT if x < 9 else BRONZE)
        px(im, x, 13, BRONZE_DEEP)
    for y in range(2, 14):
        px(im, 2, y, BRONZE_LIGHT if y < 9 else BRONZE)
        px(im, 13, y, BRONZE_DEEP)
    # 接缝
    for x in range(3, 13):
        px(im, x, 7, BRONZE_DEEP)
        px(im, x, 8, BRONZE_LIGHT if x % 2 else BRONZE)
    for y in range(3, 7):
        px(im, 8, y, BRONZE_DEEP)
    for y in range(9, 13):
        px(im, 8, y, BRONZE_DEEP)
    rivet(im, 3, 3)
    rivet(im, 11, 3)
    rivet(im, 3, 11)
    rivet(im, 11, 11)
    # 轻微磨损
    rnd = random.Random(7)
    for _ in range(14):
        x, y = rnd.randint(3, 12), rnd.randint(3, 12)
        if im.getpixel((x, y))[3] == 255:
            px(im, x, y, shade(im.getpixel((x, y)), 0.9))
    return im


def make_anchor_top():
    im = img()
    gradient_plate(im, BRONZE_LIGHT, BRONZE_DARK, seed=23)
    frame(im)
    # 独立散热平台：同心圆环 + 放射格栅
    cx, cy = 8, 8
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 4.6 <= d <= 5.8:
                px(im, x, y, BRONZE_DEEP)
            elif 3.6 <= d < 4.6:
                px(im, x, y, BRONZE_DARK)
            elif 2.6 <= d < 3.6:
                px(im, x, y, BRONZE_MID if (x + y) % 2 else BRONZE)
            elif 1.4 <= d < 2.6:
                px(im, x, y, BRONZE_DEEP if (x + y) % 2 else BRONZE_DARK)
            elif d < 1.4:
                px(im, x, y, AMBER if d < 0.8 else (196, 120, 60))
    # 放射格栅线
    for k in range(8):
        import math
        ang = k * math.pi / 4.0
        for r in (2, 3, 4):
            x = int(round(7.5 + math.cos(ang) * r))
            y = int(round(7.5 + math.sin(ang) * r))
            px(im, x, y, BRONZE_DARK if k % 2 else BRONZE_MID)
    rivet(im, 2, 2)
    rivet(im, 12, 2)
    rivet(im, 2, 12)
    rivet(im, 12, 12)
    return im


def make_anchor_screen():
    im = img()
    gradient_plate(im, BRONZE, BRONZE_DARK, seed=31)
    frame(im)
    # 屏幕内框
    for y in range(3, 13):
        for x in range(3, 13):
            px(im, x, y, SCREEN_BG)
    for x in range(2, 14):
        px(im, x, 2, BRONZE_HI if x < 8 else BRONZE_LIGHT)
        px(im, x, 13, BRONZE_DEEP)
    for y in range(2, 14):
        px(im, 2, y, BRONZE_HI if y < 8 else BRONZE_LIGHT)
        px(im, 13, y, BRONZE_DEEP)
    # 扫描线
    for y in range(4, 12, 2):
        for x in range(4, 12):
            px(im, x, y, SCREEN_EDGE)
    # 指示灯：左上红点 + 右上绿点
    px(im, 4, 4, RED)
    px(im, 5, 4, AMBER)
    px(im, 11, 4, CYAN)
    # 读数柱状/波形（青色）
    wave = [8, 9, 7, 8, 6, 7, 9, 8, 7, 6, 8, 9]
    for i, wy in enumerate(wave):
        x = 4 + i
        px(im, x, wy, CYAN)
        px(im, x, wy - 1, AMBER if i in (3, 8) else CYAN_DIM)
        px(im, x, 11, CYAN_DIM if i % 2 else SCREEN_EDGE)
    # 底部发光边
    for x in range(4, 12):
        px(im, x, 11, CYAN_DIM)
    return im


def make_detector_side():
    im = img()
    rnd = random.Random(41)
    for y in range(16):
        for x in range(16):
            t = y / 15.0
            c = tuple(clamp(STEEL_LIGHT[i] * (1 - t) + STEEL_DARK[i] * t) for i in range(3))
            px(im, x, y, c)
    # 顶/底边
    for x in range(16):
        px(im, x, 0, STEEL_DEEP)
        px(im, x, 15, STEEL_DEEP)
    # 铍青铜腰带
    for x in range(16):
        px(im, x, 2, BRONZE_LIGHT if x < 8 else BRONZE)
        px(im, x, 3, BRONZE_DARK)
    for x in range(16):
        px(im, x, 12, BRONZE_DARK)
        px(im, x, 13, BRONZE_DEEP)
    # 状态灯
    px(im, 4, 5, AMBER)
    px(im, 5, 5, shade(AMBER, 0.7))
    for x in range(4, 12):
        px(im, x, 6, STEEL_DARK)
    # 散热格栅
    for y in range(8, 11):
        for x in range(4, 12, 2):
            px(im, x, y, STEEL_DEEP)
            px(im, x + 1, y, STEEL_DARK)
            px(im, x + 1, y + 1, STEEL_LIGHT)
    rivet(im, 2, 5, STEEL_LIGHT, STEEL_DEEP)
    rivet(im, 12, 5, STEEL_LIGHT, STEEL_DEEP)
    # 噪声
    for _ in range(20):
        x, y = rnd.randint(1, 14), rnd.randint(1, 14)
        px(im, x, y, shade(im.getpixel((x, y)), 0.93))
    return im


def make_detector_top():
    im = img()
    gradient_plate(im, STEEL, STEEL_DEEP, seed=53)
    # 外框
    for i in range(16):
        px(im, i, 0, STEEL_LIGHT)
        px(im, i, 15, STEEL_DEEP)
        px(im, 0, i, STEEL_LIGHT)
        px(im, 15, i, STEEL_DEEP)
    # 表盘外环（铍青铜）
    import math
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 5.2 <= d <= 6.5:
                px(im, x, y, BRONZE if (x + y) % 3 else BRONZE_DARK)
            elif d < 5.2:
                px(im, x, y, SCREEN_BG)
    # 刻度（12 点方向及 3/6/9）
    for r in range(3, 6):
        px(im, 8, 8 - r, CYAN if r == 5 else CYAN_DIM)
        px(im, 8 + r, 8, CYAN_DIM)
        px(im, 8, 8 + r, CYAN_DIM)
        px(im, 8 - r, 8, CYAN_DIM)
    # 红/蓝弧：左侧偏红（稀薄），右侧偏蓝（浓稠）
    for deg in range(130, 230, 12):
        ang = math.radians(deg)
        x = int(round(7.5 + math.cos(ang) * 4))
        y = int(round(7.5 + math.sin(ang) * 4))
        px(im, x, y, RED)
    for deg in range(-50, 50, 12):
        ang = math.radians(deg)
        x = int(round(7.5 + math.cos(ang) * 4))
        y = int(round(7.5 + math.sin(ang) * 4))
        px(im, x, y, BLUE)
    # 指针指向右上
    for r in range(0, 5):
        x = 8 + int(round(r * 0.7))
        y = 8 - int(round(r * 0.7))
        px(im, x, y, AMBER if r < 4 else BRONZE_HI)
    px(im, 8, 8, (230, 230, 220))
    return im


def make_detector_bottom():
    im = img()
    gradient_plate(im, STEEL_DARK, STEEL_DEEP, seed=61)
    for i in range(16):
        px(im, i, 0, STEEL_DARK)
        px(im, i, 15, (18, 20, 24))
        px(im, 0, i, STEEL_DARK)
        px(im, 15, i, (18, 20, 24))
    # 四个螺丝
    for (x, y) in ((3, 3), (11, 3), (3, 11), (11, 11)):
        px(im, x, y, STEEL_LIGHT)
        px(im, x + 1, y, STEEL)
        px(im, x, y + 1, STEEL_DEEP)
        px(im, x + 1, y + 1, STEEL_DEEP)
    return im


def upscale(im, factor=8):
    return im.resize((im.width * factor, im.height * factor), Image.NEAREST)


def save(im, *parts):
    path = os.path.join(*parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)
    return path


def main():
    item = make_berryllium_ingot()
    anchor_bronze = make_anchor_bronze()
    anchor_top = make_anchor_top()
    anchor_screen = make_anchor_screen()
    detector_side = make_detector_side()
    detector_top = make_detector_top()
    detector_bottom = make_detector_bottom()

    files = [
        save(item, TEX, "item", "beryllium_bronze.png"),
        save(anchor_bronze, TEX, "block", "scranton_anchor_bronze.png"),
        save(anchor_top, TEX, "block", "scranton_anchor_top.png"),
        save(anchor_screen, TEX, "block", "scranton_anchor_screen.png"),
        save(detector_side, TEX, "block", "hume_detector_side.png"),
        save(detector_top, TEX, "block", "hume_detector_top.png"),
        save(detector_bottom, TEX, "block", "hume_detector_bottom.png"),
    ]

    # 预览图：4 列网格，8 倍放大，深色底
    tiles = [item, anchor_bronze, anchor_top, anchor_screen, detector_side, detector_top, detector_bottom]
    scale = 8
    gap = 12
    cols = 4
    rows = (len(tiles) + cols - 1) // cols
    cell = 16 * scale
    sheet = Image.new("RGBA", (cols * cell + (cols + 1) * gap, rows * cell + (rows + 1) * gap), (30, 32, 36, 255))
    for i, tile in enumerate(tiles):
        tx = gap + (i % cols) * (cell + gap)
        ty = gap + (i // cols) * (cell + gap)
        sheet.alpha_composite(upscale(tile, scale), (tx, ty))
    save(sheet, DOCS, "hume_assets_preview.png")
    for path in files:
        print("wrote", os.path.relpath(path, ROOT))


if __name__ == "__main__":
    main()
