#!/usr/bin/env python3
"""程序化生成《钢铁雄心4》精简版的贴图资源（地图、UI、旗帜、图标）。
用法：python3 tools/generate_art.py
依赖：Pillow
"""
import os
import re
import json
import math
import random
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance, ImageChops

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
WORLD = os.path.join(ROOT, "app", "src", "main", "java", "com", "honggezinezi", "hoi4", "game", "World.kt")

for sub in ["map", "ui", "flags"]:
    os.makedirs(os.path.join(ASSETS, sub), exist_ok=True)

# ---------------------------------------------------------------- parse world data
src = open(WORLD, encoding="utf-8").read()
map_data = json.load(open(os.path.join(ROOT, "tools", "map_data.json"), encoding="utf-8"))
provinces = []
for mp in map_data["provinces"]:
    provinces.append(dict(
        id=mp["id"], name=mp["name"], owner=mp["owner"], terrain=mp["terrain"],
        vp=mp["vp"], polys=mp["polygons"]
    ))
neutral_land = map_data.get("neutral_land", [])

colors = {}
for m in re.finditer(r'CountrySeed\("([A-Z]+)", "[^"]+", "([0-9a-fA-F]{6})"', src):
    colors[m.group(1)] = tuple(int(m.group(2)[i:i + 2], 16) for i in (0, 2, 4))


def hexc(s):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def grain(img, sigma=24, strength=0.12):
    n = Image.effect_noise(img.size, sigma).convert("L")
    gray = Image.merge("RGB", (n, n, n))
    return Image.blend(img.convert("RGB"), gray, strength)


# ---------------------------------------------------------------- terrain patterns (2x map size)
MAP_W, MAP_H = 2000, 1280


def make_terrain(terrain, seed):
    random.seed(seed)
    W, H = MAP_W, MAP_H
    d = ImageDraw.Draw
    if terrain == "PLAINS":
        img = Image.new("RGB", (W, H), (86, 112, 62))
        img = grain(img, 26, 0.13)
        dr = ImageDraw.Draw(img, "RGBA")
        for _ in range(900):
            x, y = random.randrange(W), random.randrange(H)
            rw, rh = random.randint(8, 34), random.randint(3, 9)
            c = (random.randint(70, 130), random.randint(95, 150), random.randint(45, 85), random.randint(12, 30))
            dr.ellipse((x - rw, y - rh, x + rw, y + rh), fill=c)
        for x in range(-H, W, 90):
            dr.line((x, 0, x + 260, H), fill=(60, 84, 44, 34), width=2)
    elif terrain == "FOREST":
        img = Image.new("RGB", (W, H), (44, 76, 44))
        img = grain(img, 24, 0.12)
        dr = ImageDraw.Draw(img, "RGBA")
        for _ in range(3200):
            x, y = random.randrange(W), random.randrange(H)
            r = random.randint(3, 7)
            dr.ellipse((x - r, y - r, x + r, y + r), fill=(22, 48, 26, random.randint(120, 190)))
            dr.arc((x - r, y - r, x + r, y + r), 200, 340, fill=(78, 118, 64, 150), width=1)
    elif terrain == "HILLS":
        img = Image.new("RGB", (W, H), (112, 100, 66))
        img = grain(img, 26, 0.12)
        dr = ImageDraw.Draw(img, "RGBA")
        for row in range(0, H + 80, 42):
            pts = []
            for x in range(-20, W + 40, 28):
                pts.append((x, row + math.sin(x / 90.0 + row) * 12 + random.randint(-4, 4)))
            dr.line(pts, fill=(76, 66, 40, 80), width=3)
            dr.line([(px, py + 4) for px, py in pts], fill=(150, 134, 86, 55), width=2)
        for _ in range(500):
            x, y = random.randrange(W), random.randrange(H)
            dr.ellipse((x - 20, y - 6, x + 20, y + 6), fill=(90, 78, 48, 35))
    elif terrain == "MOUNTAIN":
        img = Image.new("RGB", (W, H), (98, 92, 84))
        img = grain(img, 28, 0.12)
        dr = ImageDraw.Draw(img, "RGBA")
        for _ in range(140):
            x0, y0 = random.randrange(W), random.randrange(H)
            width = random.randint(90, 220)
            peak = random.randint(30, 80)
            pts = [(x0, y0), (x0 + width * 0.3, y0 - peak * 0.7), (x0 + width * 0.45, y0 - peak * 0.45),
                   (x0 + width * 0.62, y0 - peak), (x0 + width, y0)]
            dr.line(pts, fill=(48, 44, 38, 150), width=5, joint="curve")
            dr.line([(px + 3, py - 3) for px, py in pts], fill=(210, 204, 192, 70), width=2)
            px, py = pts[3]
            dr.polygon([(px - 18, py + 28), (px, py), (px + 20, py + 28)], fill=(226, 226, 226, 120))
    elif terrain == "URBAN":
        img = Image.new("RGB", (W, H), (94, 90, 82))
        img = grain(img, 24, 0.12)
        dr = ImageDraw.Draw(img, "RGBA")
        for x in range(0, W, 46):
            dr.line((x, 0, x, H), fill=(52, 50, 46, 110), width=2)
        for y in range(0, H, 46):
            dr.line((0, y, W, y), fill=(52, 50, 46, 110), width=2)
        for _ in range(1400):
            x, y = random.randrange(W), random.randrange(H)
            w, h = random.randint(8, 20), random.randint(6, 16)
            c = random.choice([(124, 114, 96, 160), (78, 74, 68, 170), (150, 138, 112, 120), (58, 54, 50, 170)])
            dr.rectangle((x, y, x + w, y + h), fill=c)
    elif terrain == "DESERT":
        img = Image.new("RGB", (W, H), (154, 134, 92))
        img = grain(img, 22, 0.10)
        dr = ImageDraw.Draw(img, "RGBA")
        for row in range(0, H + 60, 40):
            pts = []
            for x in range(-20, W + 40, 30):
                pts.append((x, row + math.sin(x / 120.0 + row * 0.2) * 14))
            dr.line(pts, fill=(190, 168, 118, 60), width=3)
            dr.line([(px, py + 8) for px, py in pts], fill=(120, 102, 68, 65), width=3)
        for _ in range(1000):
            x, y = random.randrange(W), random.randrange(H)
            dr.point((x, y), fill=(210, 190, 140, 90))
    else:
        img = Image.new("RGB", (W, H), (90, 110, 70))
    return img


terrain_used = sorted(set(p["terrain"] for p in provinces) | {"PLAINS", "DESERT"})
patterns = {t: make_terrain(t, 1000 + i) for i, t in enumerate(terrain_used)}
print("terrains:", terrain_used)

land = Image.new("RGBA", (MAP_W, MAP_H), (0, 0, 0, 0))
for p in provinces:
    for poly in p["polys"]:
        pts = [(x * 2, y * 2) for x, y in poly]
        mask = Image.new("L", (MAP_W, MAP_H), 0)
        ImageDraw.Draw(mask).polygon(pts, fill=255)
        land.paste(patterns[p["terrain"]], (0, 0), mask)

# 非可玩地区（中东、冰岛等）也画上地形，避免地图出现空洞
neutral_mask = Image.new("L", (MAP_W, MAP_H), 0)
for poly in neutral_land:
    pts = [(x * 2, y * 2) for x, y in poly]
    if len(pts) < 3:
        continue
    cy = sum(p[1] for p in pts) / len(pts)
    terrain = "DESERT" if cy < 360 else "PLAINS"
    mask = Image.new("L", (MAP_W, MAP_H), 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    land.paste(patterns[terrain], (0, 0), mask)
    neutral_mask = ImageChops.lighter(neutral_mask, mask)
if neutral_mask.getbbox() is not None:
    dark = Image.new("RGBA", (MAP_W, MAP_H), (8, 10, 12, 95))
    land = Image.composite(Image.alpha_composite(land, dark), land, neutral_mask)

coast = Image.new("RGBA", (MAP_W, MAP_H), (0, 0, 0, 0))
cd = ImageDraw.Draw(coast)
for p in provinces:
    for poly in p["polys"]:
        pts = [(x * 2, y * 2) for x, y in poly]
        cd.line(pts + [pts[0]], fill=(8, 18, 26, 210), width=7, joint="curve")
border = Image.new("RGBA", (MAP_W, MAP_H), (0, 0, 0, 0))
bd = ImageDraw.Draw(border)
for p in provinces:
    for poly in p["polys"]:
        pts = [(x * 2, y * 2) for x, y in poly]
        bd.line(pts + [pts[0]], fill=(28, 24, 18, 235), width=3, joint="curve")
        bd.line([(x, y - 2) for x, y in pts] + [(pts[0][0], pts[0][1] - 2)], fill=(235, 220, 180, 40), width=1, joint="curve")
for poly in neutral_land:
    pts = [(x * 2, y * 2) for x, y in poly]
    if len(pts) >= 3:
        bd.line(pts + [pts[0]], fill=(24, 22, 18, 150), width=2, joint="curve")

land = Image.alpha_composite(land, coast)
land = Image.alpha_composite(land, border)
# 世界坐标 y 向上，Pillow 坐标 y 向下，保存前垂直翻转，保证游戏里北朝上
land = land.transpose(Image.FLIP_TOP_BOTTOM)
land.save(os.path.join(ASSETS, "map", "terrain_map.png"), optimize=True)
print("terrain_map.png", land.size)

# ---------------------------------------------------------------- ocean tile
def make_ocean(size=256):
    random.seed(7)
    base = Image.new("RGB", (size, size), (15, 34, 55))
    base = grain(base, 20, 0.10)
    tile = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    dr = ImageDraw.Draw(tile)
    for _ in range(34):
        x, y = random.randrange(size), random.randrange(size)
        length = random.randint(24, 80)
        color = random.choice([(34, 68, 98, 80), (24, 52, 78, 90), (48, 86, 116, 50)])
        pts = [(x + i, y + math.sin(i / 10.0) * 3) for i in range(0, length, 6)]
        for ox in (-size, 0, size):
            for oy in (-size, 0, size):
                dr.line([(px + ox, py + oy) for px, py in pts], fill=color, width=2)
    return Image.alpha_composite(base.convert("RGBA"), tile)


ocean = make_ocean()
ocean.save(os.path.join(ASSETS, "map", "ocean.png"))
print("ocean.png")

# ---------------------------------------------------------------- menu background
def make_menu_bg():
    W, H = 1280, 720
    bg = Image.new("RGB", (W, H), (10, 20, 32))
    for y in range(H):
        t = y / H
        c = (int(8 + 10 * t), int(18 + 14 * t), int(30 + 18 * t))
        ImageDraw.Draw(bg).line((0, y, W, y), fill=c)
    tile = ocean.resize((256, 256))
    for x in range(0, W, 256):
        for y in range(0, H, 256):
            bg.paste(tile.convert("RGB"), (x, y))
    m = land.resize((1120, 717), Image.LANCZOS)
    bg.paste(m, (80, 1), m)
    bg = ImageEnhance.Brightness(bg).enhance(0.45)
    blue = Image.new("RGB", (W, H), (18, 36, 58))
    bg = Image.blend(bg, blue, 0.28)
    # vignette + top/bottom darkening
    mask = Image.new("L", (W, H), 0)
    md = ImageDraw.Draw(mask)
    for y in range(H):
        v = int(120 + 110 * abs(y - H / 2) / (H / 2))
        md.line((0, y, W, y), fill=min(255, v))
    dark = Image.new("RGB", (W, H), (4, 8, 13))
    bg = Image.composite(bg, dark, mask)
    # subtle golden compass arcs and frame
    dr = ImageDraw.Draw(bg, "RGBA")
    cx, cy = 1010, 360
    for r in (120, 190, 240):
        dr.ellipse((cx - r, cy - r, cx + r, cy + r), outline=(170, 140, 80, 45), width=2)
    for a in range(0, 360, 30):
        rad = math.radians(a)
        dr.line((cx + 80 * math.cos(rad), cy + 80 * math.sin(rad), cx + 240 * math.cos(rad), cy + 240 * math.sin(rad)),
                fill=(170, 140, 80, 35), width=1)
    dr.rectangle((0, 0, W - 1, H - 1), outline=(20, 24, 28, 255), width=6)
    dr.rectangle((12, 12, W - 13, H - 13), outline=(150, 122, 70, 120), width=2)
    # dark bottom band for buttons
    band = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(band).rectangle((0, 430, W, H), fill=(5, 11, 17, 120))
    bg = Image.alpha_composite(bg.convert("RGBA"), band).convert("RGB")
    return bg


menu_bg = make_menu_bg()
menu_bg.save(os.path.join(ASSETS, "ui", "menu_bg.png"), optimize=True)
print("menu_bg.png")

# ---------------------------------------------------------------- nine-patch UI textures
def rounded_gradient(size, top, bottom, radius, border, border_w, inner=None, rivet=True):
    s = 4
    w, h = size[0] * s, size[1] * s
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    grad = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(h):
        t = y / max(1, h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        gd.line((0, y, w, y), fill=c + (255,))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius=radius * s, fill=255)
    img.paste(grad, (0, 0), mask)
    dr = ImageDraw.Draw(img)
    dr.rounded_rectangle((1, 1, w - 2, h - 2), radius=radius * s, outline=border + (255,), width=border_w * s)
    if inner is not None:
        inset = 6 * s
        dr.rounded_rectangle((inset, inset, w - 1 - inset, h - 1 - inset),
                             radius=max(1, radius * s - inset // 2), outline=inner + (120,), width=max(1, s))
    if rivet:
        r = 3 * s
        for cx, cy in ((11 * s, 11 * s), (w - 11 * s, 11 * s), (11 * s, h - 11 * s), (w - 11 * s, h - 11 * s)):
            dr.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(120, 102, 64, 220), outline=(12, 12, 12, 255))
            dr.ellipse((cx - r // 2, cy - r // 2, cx + r // 2, cy + r // 2), fill=(60, 52, 34, 255))
    return img.resize(size, Image.LANCZOS)


rounded_gradient((64, 64), (30, 35, 41), (15, 19, 24), 9, (98, 84, 54), 2, (150, 128, 80), True).save(
    os.path.join(ASSETS, "ui", "panel.png"))
rounded_gradient((64, 64), (38, 43, 48), (22, 26, 31), 9, (128, 108, 64), 2, (180, 150, 90), True).save(
    os.path.join(ASSETS, "ui", "panel_modal.png"))

buttons = {
    "button_up": ((42, 48, 53), (27, 32, 37), (78, 86, 92), None),
    "button_over": ((58, 66, 70), (39, 46, 50), (150, 128, 78), None),
    "button_down": ((24, 28, 32), (33, 38, 42), (70, 64, 44), None),
    "button_checked": ((102, 84, 44), (60, 48, 24), (196, 164, 96), (240, 210, 140)),
    "button_disabled": ((28, 30, 33), (22, 24, 27), (48, 50, 53), None),
}
for name, (top, bottom, border, inner) in buttons.items():
    rounded_gradient((64, 44), top, bottom, 7, border, 2, inner, False).save(os.path.join(ASSETS, "ui", name + ".png"))
print("ui ninepatches")

# ---------------------------------------------------------------- unit / battle icons
def save_icon(img, name):
    img.resize((32, 32), Image.LANCZOS).save(os.path.join(ASSETS, "ui", name), optimize=True)


def make_infantry():
    s = 4
    img = Image.new("RGBA", (32 * s, 32 * s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    white = (255, 255, 255, 255)
    # helmet dome + brim + rifle
    d.pieslice((5 * s, 5 * s, 27 * s, 25 * s), 180, 360, fill=white)
    d.rounded_rectangle((3 * s, 14 * s, 29 * s, 18 * s), radius=2 * s, fill=white)
    d.rounded_rectangle((15 * s, 17 * s, 18 * s, 29 * s), radius=1 * s, fill=white)
    d.line((19 * s, 8 * s, 27 * s, 28 * s), fill=white, width=2 * s)
    return img


def make_armor():
    s = 4
    img = Image.new("RGBA", (32 * s, 32 * s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    white = (255, 255, 255, 255)
    d.rounded_rectangle((3 * s, 21 * s, 29 * s, 28 * s), radius=3 * s, fill=white)
    d.polygon([(11 * s, 20 * s), (7 * s, 14 * s), (23 * s, 14 * s), (27 * s, 20 * s)], fill=white)
    d.rounded_rectangle((12 * s, 8 * s, 21 * s, 15 * s), radius=2 * s, fill=white)
    d.rectangle((21 * s, 10 * s, 31 * s, 12 * s), fill=white)
    return img


def make_battle():
    s = 4
    W = 48 * s
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx = cy = W / 2
    def star(points, r1, r2, fill):
        pts = []
        for i in range(points * 2):
            a = math.pi * i / points - math.pi / 2
            r = (r1 if i % 2 == 0 else r2) * s
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
        d.polygon(pts, fill=fill)
    star(10, 21, 8, (120, 24, 16, 255))
    star(10, 17, 6, (226, 70, 34, 255))
    star(8, 12, 4, (255, 176, 60, 255))
    d.ellipse((cx - 5 * s, cy - 5 * s, cx + 5 * s, cy + 5 * s), fill=(255, 240, 190, 255))
    return img


save_icon(make_infantry(), "unit_inf.png")
save_icon(make_armor(), "unit_armor.png")
make_battle().resize((48, 48), Image.LANCZOS).save(os.path.join(ASSETS, "ui", "battle.png"), optimize=True)
print("icons")

# ---------------------------------------------------------------- flags
FW, FH = 64, 40


def new_flag(bg):
    return Image.new("RGBA", (FW * 4, FH * 4), bg + (255,))


def finish_flag(img, tag):
    s = 4
    base = img.resize((FW, FH), Image.LANCZOS).convert("RGBA")
    # fabric grain + shading + dark edge
    base = grain(base.convert("RGB"), 14, 0.06).convert("RGBA")
    w, h = base.size
    dr = ImageDraw.Draw(base, "RGBA")
    dr.rectangle((0, 0, w - 1, h - 1), outline=(12, 12, 12, 200), width=2)
    dr.rectangle((2, 2, w - 3, h // 2), outline=(255, 255, 255, 28), width=1)
    base.save(os.path.join(ASSETS, "flags", tag + ".png"), optimize=True)


def stripes(tag, colors, vertical=False, proportions=None):
    img = new_flag(colors[0])
    d = ImageDraw.Draw(img)
    W, H, s = FW * 4, FH * 4, 4
    parts = proportions or [1] * len(colors)
    total = sum(parts)
    acc = 0
    for c, p in zip(colors, parts):
        a = acc / total
        b = (acc + p) / total
        if vertical:
            d.rectangle((int(a * W), 0, int(b * W), H), fill=c)
        else:
            d.rectangle((0, int(a * H), W, int(b * H)), fill=c)
        acc += p
    finish_flag(img, tag)


BLACK = (28, 28, 30); WHITE = (236, 236, 230); RED = (178, 44, 44); BLUE = (42, 66, 132)
GREEN = (42, 120, 74); YELLOW = (232, 198, 80); ORANGE = (214, 122, 48); GOLD = (210, 170, 70)
DKBLUE = (26, 52, 96)

stripes("GER", [BLACK, WHITE, RED])
stripes("FRA", [BLUE, WHITE, RED], vertical=True)
# ENG St George
img = new_flag(WHITE); d = ImageDraw.Draw(img)
d.rectangle((0, FH * 2 - 18, FW * 4, FH * 2 + 18), fill=RED); d.rectangle((FW * 2 - 18, 0, FW * 2 + 18, FH * 4), fill=RED)
finish_flag(img, "ENG")
# SOV
img = new_flag(RED); d = ImageDraw.Draw(img)
def star(d, cx, cy, r, fill, s=4, pts=5):
    arr = []
    for i in range(pts * 2):
        a = math.pi * i / pts - math.pi / 2
        rr = r if i % 2 == 0 else r * 0.42
        arr.append((cx + rr * math.cos(a) * s, cy + rr * math.sin(a) * s))
    d.polygon(arr, fill=fill)
star(d, FW * 2, FH * 2, 12, GOLD)
finish_flag(img, "SOV")
stripes("ITA", [GREEN, WHITE, RED], vertical=True)
img = new_flag(WHITE); d = ImageDraw.Draw(img)
d.ellipse((FW * 2 - 24, FH * 2 - 24, FW * 2 + 24, FH * 2 + 24), outline=GOLD, width=5)
finish_flag(img, "ITA")
stripes("POL", [WHITE, RED])
stripes("SPA", [RED, YELLOW, RED], proportions=[1, 2, 1])
stripes("POR", [GREEN, RED], vertical=True, proportions=[2, 3])
stripes("IRE", [GREEN, WHITE, ORANGE], vertical=True)
stripes("NET", [ORANGE, WHITE, BLUE])
# Nordic cross helper
def nordic(tag, bg, cross, outline=None):
    img = new_flag(bg); d = ImageDraw.Draw(img)
    W, H = FW * 4, FH * 4
    if outline:
        d.rectangle((W * 0.34 - 12, 0, W * 0.34 + 34, H), fill=outline)
        d.rectangle((0, H * 0.5 - 12, W, H * 0.5 + 46), fill=outline)
    d.rectangle((W * 0.34, 0, W * 0.34 + 22, H), fill=cross)
    d.rectangle((0, H * 0.5 - 6, W, H * 0.5 + 34), fill=cross)
    finish_flag(img, tag)
nordic("DEN", RED, WHITE)
nordic("NOR", RED, DKBLUE, WHITE)
nordic("SWE", DKBLUE, YELLOW)
nordic("FIN", WHITE, DKBLUE)
# CZE
img = new_flag(WHITE); d = ImageDraw.Draw(img)
d.rectangle((0, FH * 2, FW * 4, FH * 4), fill=RED)
d.polygon([(0, 0), (FW * 2, FH * 2), (0, FH * 4)], fill=BLUE)
finish_flag(img, "CZE")
stripes("AUT", [RED, WHITE, RED])
stripes("HUN", [RED, WHITE, GREEN])
stripes("YUG", [BLUE, WHITE, RED])
stripes("ROM", [BLUE, YELLOW, RED], vertical=True)
stripes("BUL", [WHITE, GREEN, RED])
# GRE
img = new_flag(BLUE); d = ImageDraw.Draw(img); W, H = FW * 4, FH * 4
for i in range(1, 9, 2):
    d.rectangle((0, i * H // 9, W, (i + 1) * H // 9), fill=WHITE)
d.rectangle((0, 0, W * 0.38, H * 5 // 9), fill=BLUE)
d.rectangle((W * 0.16, 0, W * 0.22, H * 5 // 9), fill=WHITE)
d.rectangle((0, H * 2 // 9, W * 0.38, H * 2 // 9 + H // 14), fill=WHITE)
finish_flag(img, "GRE")
# TUR
img = new_flag(RED); d = ImageDraw.Draw(img)
cx, cy = FW * 2, FH * 2
d.ellipse((cx - 52, cy - 38, cx + 26, cy + 38), fill=WHITE)
d.ellipse((cx - 26, cy - 38, cx + 46, cy + 38), fill=RED)
star(d, cx + 22, cy, 7, WHITE)
finish_flag(img, "TUR")
# BAL
stripes("BAL", [(96, 32, 42), WHITE, (96, 32, 42)], vertical=False, proportions=[2, 1, 2])
# BEL / SWI / ALB
stripes("BEL", [BLACK, YELLOW, RED], vertical=True)
img = new_flag(RED); d = ImageDraw.Draw(img)
cx, cy = FW * 2, FH * 2
d.rectangle((cx - 9, cy - 34, cx + 9, cy + 34), fill=WHITE)
d.rectangle((cx - 34, cy - 9, cx + 34, cy + 9), fill=WHITE)
finish_flag(img, "SWI")
img = new_flag((150, 28, 32)); d = ImageDraw.Draw(img)
d.polygon([(cx - 34, cy - 6), (cx - 6, cy - 26), (cx, cy - 40), (cx + 6, cy - 26), (cx + 34, cy - 6),
           (cx + 14, cy + 6), (cx + 20, cy + 30), (cx, cy + 14), (cx - 20, cy + 30), (cx - 14, cy + 6)],
          fill=(18, 18, 18))
finish_flag(img, "ALB")
print("flags", len([f for f in os.listdir(os.path.join(ASSETS, "flags"))]))
print("DONE")

# ================================================================ HoI4-style UI theme
# 更厚重的钢质面板、双线黄铜边框、铆钉、徽章和兵牌底图。

def _gradient_rgba(w, h, top, bottom):
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        d.line((0, y, w, y), fill=c + (255,))
    return img


def _add_metal_noise(img, strength=0.10):
    rgb = img.convert("RGB")
    n = Image.effect_noise(img.size, 24).convert("L")
    grey = Image.merge("RGB", (n, n, n))
    out = Image.blend(rgb, grey, strength)
    return Image.merge("RGBA", (*out.split(), img.getchannel("A")))


def _rinse(img, size):
    return img.resize(size, Image.LANCZOS)


def hoi_panel(size, top, bottom, brass, inner, modal=False):
    s = 4
    W = H = size * s
    img = _gradient_rgba(W, H, top, bottom)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), radius=10 * s, fill=255)
    img.putalpha(mask)
    img = _add_metal_noise(img, 0.11)
    d = ImageDraw.Draw(img)
    # 外沿暗色倒角
    d.rounded_rectangle((0, 0, W - 1, H - 1), radius=10 * s, outline=(5, 7, 9, 255), width=2 * s)
    # 外层黄铜线
    d.rounded_rectangle((4 * s, 4 * s, W - 1 - 4 * s, H - 1 - 4 * s), radius=8 * s,
                        outline=brass + (255,), width=2 * s)
    # 内层亮金高光
    d.rounded_rectangle((8 * s, 8 * s, W - 1 - 8 * s, H - 1 - 8 * s), radius=6 * s,
                        outline=inner + (115,), width=max(1, s))
    # 内侧阴影
    d.rounded_rectangle((13 * s, 13 * s, W - 1 - 13 * s, H - 1 - 13 * s), radius=4 * s,
                        outline=(0, 0, 0, 150), width=max(1, s))
    # 四角铆钉 + 角花
    for cx, cy in ((15 * s, 15 * s), (W - 15 * s, 15 * s), (15 * s, H - 15 * s), (W - 15 * s, H - 15 * s)):
        r = 3 * s
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=brass + (255,), outline=(20, 18, 14, 255), width=max(1, s))
        d.ellipse((cx - r // 2, cy - r // 2, cx + r // 2, cy + r // 2), fill=inner + (220,))
    if modal:
        for ox in (0, W):
            for oy in (0, H):
                d.line((ox, oy, ox + (12 if ox == 0 else -12), oy), fill=inner + (150,), width=max(1, s))
                d.line((ox, oy, ox, oy + (12 if oy == 0 else -12)), fill=inner + (150,), width=max(1, s))
    return _rinse(img, (size, size))


def hoi_button(top, bottom, border, inner=None, bright=False):
    s = 4
    W, H = 96 * s, 48 * s
    img = _gradient_rgba(W, H, top, bottom)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), radius=5 * s, fill=255)
    img.putalpha(mask)
    img = _add_metal_noise(img, 0.08)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, W - 1, H - 1), radius=5 * s, outline=(7, 9, 11, 255), width=2 * s)
    d.rounded_rectangle((3 * s, 3 * s, W - 1 - 3 * s, H - 1 - 3 * s), radius=4 * s,
                        outline=border + (255,), width=2 * s)
    d.line((9 * s, 7 * s, W - 9 * s, 7 * s), fill=(255, 255, 255, 55 if bright else 28), width=max(1, s))
    d.line((9 * s, H - 8 * s, W - 9 * s, H - 8 * s), fill=(0, 0, 0, 120), width=max(1, s))
    if inner is not None:
        d.rounded_rectangle((8 * s, 8 * s, W - 1 - 8 * s, H - 1 - 8 * s), radius=3 * s,
                            outline=inner + (180,), width=max(1, s))
    return _rinse(img, (96, 48))


def hoi_bar(top, bottom, brass, edge_bottom=True):
    s = 4
    W, H = 96 * s, 56 * s
    img = _gradient_rgba(W, H, top, bottom)
    img = _add_metal_noise(img, 0.10)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, W - 1, H - 1), outline=(6, 8, 10, 255), width=2 * s)
    inset = 3 * s
    d.rectangle((inset, inset, W - 1 - inset, H - 1 - inset), outline=brass + (255,), width=2 * s)
    ly = H - 11 * s if edge_bottom else 11 * s
    d.line((0, ly, W, ly), fill=brass + (220,), width=2 * s)
    d.line((0, ly + (4 * s if edge_bottom else -4 * s), W,
            ly + (4 * s if edge_bottom else -4 * s)), fill=(220, 198, 144, 90), width=max(1, s))
    for cy in (16 * s, H - 17 * s):
        for cx in (16 * s, W - 16 * s):
            r = 3 * s
            d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=brass + (230,), outline=(18, 16, 12, 255), width=max(1, s))
    return _rinse(img, (96, 56))


def hoi_counter(base, stripe):
    s = 4
    W, H = 96 * s, 40 * s
    img = _gradient_rgba(W, H, tuple(min(255, c + 26) for c in base), base)
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), radius=5 * s, fill=255)
    img.putalpha(mask)
    img = _add_metal_noise(img, 0.08)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, W - 1, H - 1), radius=5 * s, outline=(5, 7, 9, 255), width=2 * s)
    d.rounded_rectangle((3 * s, 3 * s, W - 1 - 3 * s, H - 1 - 3 * s), radius=4 * s,
                        outline=(204, 172, 102, 255), width=2 * s)
    d.rectangle((14 * s, 26 * s, W - 14 * s, 30 * s), fill=stripe + (255,))
    for x in range(14 * s, W - 14 * s, 12 * s):
        d.polygon([(x, 26 * s), (x + 6 * s, 26 * s), (x + 12 * s, 30 * s), (x + 6 * s, 30 * s)],
                  fill=(24, 22, 18, 200))
    return _rinse(img, (96, 40))


def make_crest():
    s = 4
    N = 160 * s
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx = cy = N / 2
    gold = (206, 170, 96, 255)
    light = (246, 222, 160, 255)
    dark = (26, 28, 30, 255)
    # 外圈光芒
    for i in range(32):
        if i % 2:
            continue
        a0 = math.pi * 2 * i / 32
        a1 = math.pi * 2 * (i + 0.7) / 32
        d.polygon([(cx, cy),
                   (cx + 76 * s * math.cos(a0), cy + 76 * s * math.sin(a0)),
                   (cx + 64 * s * math.cos((a0 + a1) / 2), cy + 64 * s * math.sin((a0 + a1) / 2))],
                  fill=(176, 142, 76, 150))
    # 外环
    for r, w, col in ((64, 6, dark), (64, 3, gold), (54, 5, gold), (54, 2, light), (40, 8, dark)):
        d.ellipse((cx - r * s, cy - r * s, cx + r * s, cy + r * s), outline=col, width=w * s)
    # 中央星
    pts = []
    for i in range(10):
        a = math.pi * i / 5 - math.pi / 2
        r = (34 if i % 2 == 0 else 14) * s
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    d.polygon(pts, fill=light, outline=gold)
    d.ellipse((cx - 9 * s, cy - 9 * s, cx + 9 * s, cy + 9 * s), fill=gold, outline=dark, width=2 * s)
    # 左右翅翼
    for sign in (-1, 1):
        for k in range(4):
            y0 = cy - (26 - k * 12) * s
            d.polygon([(cx + sign * 28 * s, y0),
                       (cx + sign * (78 - k * 10) * s, y0 - 10 * s),
                       (cx + sign * (52 + k * 6) * s, y0 + 8 * s)],
                      fill=(156, 126, 68, 200))
            d.line([(cx + sign * 28 * s, y0),
                    (cx + sign * (78 - k * 10) * s, y0 - 10 * s)], fill=(246, 222, 160, 140), width=max(1, s))
    return _rinse(img, (160, 160))


def make_title_plaque():
    s = 2
    W, H = 900 * s, 120 * s
    img = _gradient_rgba(W, H, (34, 40, 48), (12, 16, 22))
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), radius=8 * s, fill=255)
    img.putalpha(mask)
    img = _add_metal_noise(img, 0.10)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, W - 1, H - 1), radius=8 * s, outline=(5, 7, 9, 255), width=2 * s)
    d.rounded_rectangle((6 * s, 6 * s, W - 1 - 6 * s, H - 1 - 6 * s), radius=6 * s,
                        outline=(200, 168, 96, 255), width=2 * s)
    d.rounded_rectangle((12 * s, 12 * s, W - 1 - 12 * s, H - 1 - 12 * s), radius=4 * s,
                        outline=(242, 218, 154, 90), width=max(1, s))
    # 中央放射线
    cx, cy = W / 2, H / 2
    for i in range(28):
        if i % 2:
            continue
        a = math.pi * i / 14
        d.line((cx, cy, cx + 380 * s * math.cos(a), cy + 380 * s * math.sin(a)),
               fill=(190, 158, 90, 26), width=max(1, s))
    # 左右角花
    for ox in (34 * s, W - 34 * s):
        d.regular_polygon((ox, cy, 12 * s), 4, rotation=45, fill=(190, 156, 92, 255))
        d.regular_polygon((ox, cy, 7 * s), 4, rotation=45, fill=(28, 30, 32, 255))
        d.line((ox, cy, ox + (60 if ox < W / 2 else -60) * s, cy), fill=(200, 168, 96, 130), width=2 * s)
    return _rinse(img, (900, 120))


hoi_panel(96, (36, 43, 50), (17, 21, 26), (188, 158, 92), (240, 216, 152)).save(
    os.path.join(ASSETS, "ui", "panel.png"), optimize=True)
hoi_panel(96, (45, 50, 56), (22, 26, 31), (214, 180, 108), (255, 232, 174), modal=True).save(
    os.path.join(ASSETS, "ui", "panel_modal.png"), optimize=True)
buttons = {
    "button_up": ((54, 61, 67), (30, 36, 41), (112, 106, 82), None, False),
    "button_over": ((72, 80, 86), (43, 50, 56), (190, 160, 96), (244, 216, 150), True),
    "button_down": ((28, 33, 38), (40, 46, 52), (120, 104, 68), None, False),
    "button_checked": ((126, 102, 54), (66, 52, 28), (228, 194, 118), (255, 230, 160), True),
    "button_disabled": ((34, 36, 39), (25, 27, 30), (66, 64, 58), None, False),
}
for name, (top, bottom, border, inner, bright) in buttons.items():
    hoi_button(top, bottom, border, inner, bright).save(
        os.path.join(ASSETS, "ui", name + ".png"), optimize=True)
hoi_bar((32, 38, 45), (14, 18, 23), (190, 158, 92), edge_bottom=True).save(
    os.path.join(ASSETS, "ui", "topbar.png"), optimize=True)
hoi_bar((26, 32, 39), (10, 14, 19), (170, 142, 82), edge_bottom=False).save(
    os.path.join(ASSETS, "ui", "bottombar.png"), optimize=True)
hoi_counter((48, 56, 48), (156, 132, 78)).save(
    os.path.join(ASSETS, "ui", "counter_inf.png"), optimize=True)
hoi_counter((46, 48, 52), (168, 60, 48)).save(
    os.path.join(ASSETS, "ui", "counter_armor.png"), optimize=True)
make_crest().save(os.path.join(ASSETS, "ui", "crest.png"), optimize=True)
make_title_plaque().save(os.path.join(ASSETS, "ui", "title_plaque.png"), optimize=True)
print("hoi4 ui theme")
