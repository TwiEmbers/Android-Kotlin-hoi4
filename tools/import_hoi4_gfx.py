#!/usr/bin/env python3
"""从用户自备的钢4 gfx/interface 目录挑选核心 UI 贴图，转换为 Android 可用 PNG。

只转换少量顶栏/图标/通用面板素材；输出目录 app/src/main/assets/hoi4_gfx 已被 .gitignore 忽略。
"""
import argparse
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "hoi4_gfx")

FILES = {
    "topbar/background.dds": ("topbar_bg.png", 1400),
    "generic_header.dds": ("generic_header.png", None),
    "generic_popup_win.dds": ("popup_bg.png", None),
    "pol_power_icon.dds": ("pol_power.png", None),
    "manpower_icon.dds": ("manpower.png", None),
    "factory_wrench_icon.dds": ("civ_factory.png", None),
    "military_factory_icon.dds": ("mil_factory.png", None),
    "equipment_icon.dds": ("equipment.png", None),
    "construction_icon.dds": ("construction.png", None),
    "world_tension_icon.dds": ("world_tension.png", None),
    "stability_icon.dds": ("stability.png", None),
    "war_support_icon.dds": ("war_support.png", None),
    "command_power_icon.dds": ("command_power.png", None),
}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", required=True, help="gfx/interface 目录")
    args = ap.parse_args()
    os.makedirs(OUT, exist_ok=True)
    for rel, (name, width) in FILES.items():
        path = os.path.join(args.input, rel)
        if not os.path.exists(path):
            print("missing:", rel)
            continue
        try:
            im = Image.open(path).convert("RGBA")
        except Exception as e:
            print("failed:", rel, e)
            continue
        if width and im.width > width:
            h = max(1, int(im.height * width / im.width))
            im = im.resize((width, h), Image.LANCZOS)
        im.save(os.path.join(OUT, name), optimize=True)
        print("saved:", name, im.size)


if __name__ == "__main__":
    main()
