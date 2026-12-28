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
    "menu_top_bg.dds": ("menu_top.png", None),
    "menu.dds": ("menu_panel.png", None),
    "select_date_bg.dds": ("select_date_bg.png", None),
    "select_date_1936.dds": ("select_date_1936.png", None),
    "select_date_1939.dds": ("select_date_1939.png", None),
    "main_screens_bottom.dds": ("bottom_bar.png", None),
    "frontend_panel_button_center.dds": ("button_official.png", None),
    "country_selection_bg.dds": ("country_selection_bg.png", None),
    "country_selection_minor_entry.dds": ("country_selection_entry.png", None),
    "province_header.dds": ("province_header.png", None),
    "onmap_unit_counter.dds": ("unit_counter.png", None),
    "onmap_unit_counter_selected.dds": ("unit_counter_selected.png", None),
    "counters/divisions_small/onmap_unit_infantry_icon.dds": ("unit_infantry_icon.png", None),
    "diplo_action_imp_relations_bg.dds": ("diplo_panel.png", None),
    "theatre_army_group.dds": ("army_group_badge.png", None),
    "theatre_army_group_selected.dds": ("army_group_badge_selected.png", None),
    "theatre_selection_background.dds": ("army_card_bg.png", None),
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
    # 速度/日期控件的裁切：暂停/播放图标和速度档位条
    try:
        pause = Image.open(os.path.join(args.input, "date_pause_button.dds")).convert("RGBA")
        pause.crop((0, 0, 206, 28)).save(os.path.join(OUT, "speed_panel.png"), optimize=True)
        pause.crop((206, 0, 280, 28)).save(os.path.join(OUT, "speed_pause.png"), optimize=True)
        play = Image.open(os.path.join(args.input, "date_pause_button_bg.dds")).convert("RGBA")
        play.crop((0, 0, 74, 28)).save(os.path.join(OUT, "speed_play.png"), optimize=True)
        step = Image.open(os.path.join(args.input, "topbar", "speed_step.dds")).convert("RGBA")
        step.crop((28, 0, 56, 10)).save(os.path.join(OUT, "speed_pip.png"), optimize=True)
        print("saved: speed widgets")
    except Exception as e:
        print("speed textures skipped:", e)


if __name__ == "__main__":
    main()
