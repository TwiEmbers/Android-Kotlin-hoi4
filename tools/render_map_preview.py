#!/usr/bin/env python3
"""从 terrain_map.png + map_data.json 生成文档用的地图预览图。"""
import json
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAP = os.path.join(ROOT, "app", "src", "main", "assets", "map", "terrain_map.png")
OCEAN = os.path.join(ROOT, "app", "src", "main", "assets", "map", "ocean.png")
DATA = os.path.join(ROOT, "tools", "map_data.json")
OUT = os.path.join(ROOT, "docs", "map_preview.png")
FONT = "/system/fonts/NotoSansCJK-Regular.ttc"


def centroid(poly):
    a = 0.0
    mx = 0.0
    my = 0.0
    n = len(poly)
    for i in range(n):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % n]
        cross = x1 * y2 - x2 * y1
        a += cross
        mx += (x1 + x2) * cross
        my += (y1 + y2) * cross
    if abs(a) < 1e-6:
        return sum(p[0] for p in poly) / n, sum(p[1] for p in poly) / n
    return mx / (3 * a), my / (3 * a)


def polygon_area(poly):
    a = 0.0
    for i in range(len(poly)):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % len(poly)]
        a += x1 * y2 - x2 * y1
    return abs(a) / 2.0


def main():
    data = json.load(open(DATA, encoding="utf-8"))
    base = Image.new("RGBA", (1000, 640), (10, 22, 36, 255))
    ocean = Image.open(OCEAN).convert("RGBA")
    for y in range(0, 640, ocean.height):
        for x in range(0, 1000, ocean.width):
            base.alpha_composite(ocean, (x, y))
    land = Image.open(MAP).convert("RGBA").resize((1000, 640), Image.LANCZOS)
    base.alpha_composite(land)
    img = base.convert("RGB")
    draw = ImageDraw.Draw(img)
    font = ImageFont.truetype(FONT, 12, index=2)
    capitals = set(data.get("capitals", {}).values())
    placed = []
    for p in sorted(data["provinces"], key=lambda x: x["vp"], reverse=True):
        polys = p["polygons"]
        if not polys:
            continue
        poly = max(polys, key=polygon_area)
        cx, cy = centroid(poly)
        text = p["name"]
        bbox = draw.textbbox((0, 0), text, font=font)
        tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
        xs = [x for x, _ in poly]
        ys = [y for _, y in poly]
        if ((max(xs) - min(xs)) < tw * 1.25 or (max(ys) - min(ys)) < th * 2.0) and p["id"] not in capitals:
            continue
        tx = cx - tw / 2
        ty = 640 - cy - th / 2
        box = (tx - 2, ty - 2, tx + tw + 2, ty + th + 2)
        if any(not (box[2] < b[0] or box[0] > b[2] or box[3] < b[1] or box[1] > b[3]) for b in placed):
            continue
        placed.append(box)
        draw.text((tx + 1, ty + 1), text, font=font, fill=(10, 10, 10))
        draw.text((tx, ty), text, font=font, fill=(238, 232, 214))
    img.save(OUT, optimize=True)
    print("saved", OUT, len(data["provinces"]), "provinces")


if __name__ == "__main__":
    main()
