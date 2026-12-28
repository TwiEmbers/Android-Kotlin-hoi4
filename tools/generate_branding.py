#!/usr/bin/env python3
"""生成原创启动图标、仓库横幅和宣传图（不包含任何官方游戏素材）。"""
import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UI = os.path.join(ROOT, "app", "src", "main", "assets", "ui")
RES = os.path.join(ROOT, "app", "src", "main", "res")
DOCS = os.path.join(ROOT, "docs")
FONT = "/system/fonts/NotoSansCJK-Regular.ttc"

os.makedirs(DOCS, exist_ok=True)


def font(size):
    return ImageFont.truetype(FONT, size, index=2)


def gradient(w, h, top, bottom):
    img = Image.new("RGB", (w, h), (0, 0, 0))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        d.line((0, y, w, y), fill=c)
    return img


def make_bg(size, title=False):
    img = gradient(size, size, (38, 47, 57), (10, 14, 20)).convert("RGBA")
    d = ImageDraw.Draw(img, "RGBA")
    cx = cy = size / 2
    # 放射光线
    for i in range(32):
        if i % 2:
            continue
        a = math.pi * 2 * i / 32
        d.polygon([
            (cx, cy),
            (cx + size * 1.2 * math.cos(a), cy + size * 1.2 * math.sin(a)),
            (cx + size * 1.2 * math.cos(a + 0.06), cy + size * 1.2 * math.sin(a + 0.06)),
        ], fill=(214, 178, 98, 15))
    # 圆环
    for r, w, col in ((size * 0.38, max(2, size // 70), (198, 162, 92, 200)),
                      (size * 0.34, max(1, size // 150), (244, 220, 156, 90))):
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=col, width=w)
    # 暗角
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    for y in range(size):
        v = int(min(255, 150 + 105 * abs(y - size / 2) / (size / 2)))
        md.line((0, y, size, y), fill=v)
    dark = Image.new("RGB", (size, size), (2, 5, 9)).convert("RGBA")
    img = Image.composite(img, dark, mask)
    return img


def load_crest():
    return Image.open(os.path.join(UI, "crest.png")).convert("RGBA")


def make_app_icons():
    crest = load_crest()
    legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    adaptive = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
    for density, size in adaptive.items():
        folder = os.path.join(RES, "mipmap-" + density)
        os.makedirs(folder, exist_ok=True)
        bg = make_bg(size)
        bg.save(os.path.join(folder, "ic_launcher_background.webp"), "WEBP", quality=95, method=6)
        fg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        cs = int(size * 0.66)
        c = crest.resize((cs, cs), Image.LANCZOS)
        fg.alpha_composite(c, ((size - cs) // 2, (size - cs) // 2))
        fg.save(os.path.join(folder, "ic_launcher_foreground.webp"), "WEBP", quality=95, method=6)
    for density, size in legacy.items():
        folder = os.path.join(RES, "mipmap-" + density)
        os.makedirs(folder, exist_ok=True)
        bg = make_bg(size)
        cs = int(size * 0.72)
        c = crest.resize((cs, cs), Image.LANCZOS)
        base = bg.copy()
        base.alpha_composite(c, ((size - cs) // 2, (size - cs) // 2))
        base.convert("RGB").save(os.path.join(folder, "ic_launcher.webp"), "WEBP", quality=95, method=6)
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
        rnd = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        rnd.paste(base.convert("RGBA"), (0, 0), mask)
        rnd.save(os.path.join(folder, "ic_launcher_round.webp"), "WEBP", quality=95, method=6)


def make_banner():
    W, H = 1400, 420
    bg = gradient(W, H, (30, 39, 48), (8, 12, 18)).convert("RGBA")
    # 地图做暗底
    try:
        map_img = Image.open(os.path.join(DOCS, "map_preview.png")).convert("RGB")
        map_img = map_img.resize((1000, int(map_img.height * 1000 / map_img.width)), Image.LANCZOS)
        crop = map_img.crop((0, max(0, (map_img.height - H) // 2),
                             min(1000, W), max(0, (map_img.height - H) // 2) + H))
        crop = crop.resize((W, H), Image.LANCZOS)
        bg = Image.blend(bg, crop.convert("RGBA"), 0.30)
    except Exception:
        pass
    d = ImageDraw.Draw(bg, "RGBA")
    # 右侧暗角，保证文字清晰
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    for x in range(W):
        a = int(150 * min(1.0, max(0.0, (x - 380) / 700)))
        od.line((x, 0, x, H), fill=(6, 10, 15, a))
    bg = Image.alpha_composite(bg, overlay)
    d = ImageDraw.Draw(bg, "RGBA")
    # 外框
    d.rectangle((0, 0, W - 1, H - 1), outline=(18, 22, 27, 255), width=6)
    d.rectangle((16, 16, W - 17, H - 17), outline=(196, 160, 92, 170), width=2)
    # 徽章
    crest = load_crest().resize((260, 260), Image.LANCZOS)
    bg.alpha_composite(crest, (54, (H - 260) // 2))
    # 标题
    d.text((352, 72), "钢铁雄心4", font=font(104), fill=(242, 232, 208, 255))
    d.text((358, 198), "HOI4 MOBILE · KOTLIN + LIBGDX", font=font(30), fill=(212, 176, 102, 255))
    d.line((360, 250, 900, 250), fill=(196, 160, 92, 190), width=2)
    d.text((360, 268), "未玩过原版，也能看懂钢4黑话的移动端大战略", font=font(34), fill=(220, 214, 200, 255))
    # 特性标签
    chips = ["150省 26国", "19个系统", "区域空海", "原版资料库"]
    x = 360
    for chip in chips:
        tw = d.textbbox((0, 0), chip, font=font(24))[2]
        d.rounded_rectangle((x, 332, x + tw + 34, 378), radius=8,
                            fill=(24, 30, 38, 220), outline=(176, 142, 82, 220), width=2)
        d.text((x + 17, 339), chip, font=font(24), fill=(232, 214, 172, 255))
        x += tw + 50
    bg.convert("RGB").save(os.path.join(DOCS, "banner.png"), optimize=True)
    # 社交预览 logo
    logo = make_bg(512)
    c = load_crest().resize((360, 360), Image.LANCZOS)
    logo.alpha_composite(c, (76, 76))
    logo.convert("RGB").save(os.path.join(DOCS, "logo.png"), optimize=True)


if __name__ == "__main__":
    make_app_icons()
    make_banner()
    print("branding done")
