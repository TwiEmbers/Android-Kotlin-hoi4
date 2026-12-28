#!/usr/bin/env python3
"""把用户自备的《钢铁雄心4》地图文件转换成预览图和数据统计。

用法:
    python3 tools/import_hoi4_map.py \
        --map-dir /path/to/hoi4/map \
        --states-dir /path/to/hoi4/history/states \
        --countries-dir /path/to/hoi4/common/countries \
        --tags-file /path/to/hoi4/common/country_tags/00_countries.txt \
        --out /path/to/preview.png

支持扁平化目录（把 map/、history/states/、common/countries/ 里的文件都放在同一目录）。
本脚本只生成预览图/统计，不把官方地图素材放进游戏仓库。
"""
import argparse
import gzip
import os
import re
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from import_hoi4 import parse_file, val, vals, load_locale  # noqa: E402


def find_key(node, key):
    if isinstance(node, list):
        for k, v in node:
            if k == key and isinstance(v, str):
                return v
            if isinstance(v, list):
                got = find_key(v, key)
                if got is not None:
                    return got
    return None


def parse_tags(path):
    tags = {}
    if not os.path.exists(path):
        return tags
    for line in open(path, encoding="utf-8-sig", errors="replace"):
        m = re.search(r'([A-Z0-9]{3})\s*=\s*"([^"]+)"', line)
        if m:
            tags[m.group(1)] = m.group(2)
    return tags


def load_country_colors(countries_dir, tags):
    files = {}
    for root, _, names in os.walk(countries_dir):
        for n in names:
            files.setdefault(n, os.path.join(root, n))
    colors = {}
    for tag, rel in tags.items():
        fn = os.path.basename(rel)
        path = files.get(fn)
        if not path:
            continue
        try:
            src = open(path, encoding="utf-8-sig", errors="replace").read()
        except Exception:
            continue
        m = re.search(r"color\s*=\s*\{\s*(\d+)\s+(\d+)\s+(\d+)", src)
        if m:
            colors[tag] = tuple(int(m.group(i)) for i in (1, 2, 3))
    return colors


def load_states(states_dir):
    states = {}
    for root, _, names in os.walk(states_dir):
        for n in names:
            if not n.endswith(".txt"):
                continue
            path = os.path.join(root, n)
            try:
                items, _ = parse_file(path)
            except Exception:
                continue
            for k, v in items:
                if k != "state" or not isinstance(v, list):
                    continue
                sid = val(v, "id")
                if not isinstance(sid, str):
                    continue
                history = val(v, "history")
                if not isinstance(history, list):
                    history = []
                owner = find_key(history, "owner")
                if owner is None:
                    owner = find_key(v, "owner")
                cores = []
                for cv in vals(history, "add_core_of"):
                    if isinstance(cv, str):
                        cores.append(cv)
                provs = []
                for pv in vals(v, "provinces"):
                    if isinstance(pv, list):
                        for pk, _ in pv:
                            if pk.isdigit():
                                provs.append(int(pk))
                vps = []
                for vv in vals(history, "victory_points"):
                    if isinstance(vv, list):
                        pairs = [(k, x) for k, x in vv if x is not None]
                        i = 0
                        while i + 1 < len(pairs):
                            try:
                                vps.append((int(pairs[i][0]), int(pairs[i][1])))
                            except Exception:
                                pass
                            i += 2
                states[int(sid)] = {
                    "id": int(sid),
                    "owner": owner if isinstance(owner, str) else "",
                    "cores": cores,
                    "provinces": provs,
                    "vp": vps,
                    "category": val(v, "state_category") or "",
                    "name": val(v, "name") or "",
                }
    return states


def load_definitions(path):
    provinces = {}
    for line in open(path, encoding="utf-8-sig", errors="replace"):
        line = line.strip()
        if not line:
            continue
        p = line.split(";")
        if len(p) < 8:
            continue
        try:
            pid = int(p[0])
            r, g, b = int(p[1]), int(p[2]), int(p[3])
        except Exception:
            continue
        provinces[pid] = {
            "id": pid,
            "color": (r, g, b),
            "type": p[4],
            "terrain": p[6],
            "continent": p[7],
        }
    return provinces


def fallback_color(tag):
    h = sum(ord(c) * (i + 1) for i, c in enumerate(tag)) * 2654435761
    r = 90 + (h & 0x7F)
    g = 90 + ((h >> 8) & 0x7F)
    b = 90 + ((h >> 16) & 0x7F)
    return (r, g, b)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--map-dir", required=True)
    ap.add_argument("--states-dir", required=True)
    ap.add_argument("--countries-dir", required=True)
    ap.add_argument("--tags-file", required=True)
    ap.add_argument("--out", default="official_map_preview.png")
    ap.add_argument("--width", type=int, default=2816)
    ap.add_argument("--loc-dir", default="")
    ap.add_argument("--assets-dir", default="")
    ap.add_argument("--game-width", type=int, default=2048)
    ap.add_argument("--lookup-width", type=int, default=0,
                    help="省份查找图宽度；0 表示与 game-width 相同")
    args = ap.parse_args()

    defs = load_definitions(os.path.join(args.map_dir, "definition.csv"))
    states = load_states(args.states_dir)
    tags = parse_tags(args.tags_file)
    colors = load_country_colors(args.countries_dir, tags)
    loc = load_locale(args.loc_dir) if args.loc_dir else {}
    print("provinces:", len(defs), "states:", len(states), "tags:", len(tags), "country colors:", len(colors))

    prov_owner = {}
    prov_state = {}
    prov_vp = {}
    for sid, st in states.items():
        for pid in st["provinces"]:
            prov_state[pid] = sid
            prov_owner[pid] = st["owner"]
        for vp_pid, vp_value in st["vp"]:
            prov_vp[vp_pid] = prov_vp.get(vp_pid, 0) + vp_value
    print("states with owner:", sum(1 for x in states.values() if x["owner"]),
          "owners:", len({x["owner"] for x in states.values() if x["owner"]}))
    missing_color = {x["owner"] for x in states.values() if x["owner"] and x["owner"] not in colors}
    print("owners missing color:", len(missing_color), sorted(missing_color)[:15])

    prov_img = Image.open(os.path.join(args.map_dir, "provinces.bmp")).convert("RGB")
    W, H = prov_img.size
    arr = np.asarray(prov_img).astype(np.uint32)
    packed = (arr[:, :, 0] << 16) | (arr[:, :, 1] << 8) | arr[:, :, 2]
    color_to_id = {}
    for pid, d in defs.items():
        r, g, b = d["color"]
        color_to_id[(r << 16) | (g << 8) | b] = pid
    uniq, inv = np.unique(packed, return_inverse=True)
    lut_ids = np.zeros(len(uniq), dtype=np.int32)
    unmatched = 0
    for i, c in enumerate(uniq):
        pid = color_to_id.get(int(c), 0)
        if pid == 0 and int(c) != 0:
            unmatched += 1
        lut_ids[i] = pid
    ids = lut_ids[inv].reshape(H, W)
    print("unmatched map colors:", unmatched)

    max_id = max(defs.keys()) + 1
    id_palette = np.zeros((max_id, 3), dtype=np.uint8)
    id_palette[:] = (24, 40, 60)
    for pid, d in defs.items():
        if d["type"] != "land":
            if d["type"] == "lake":
                id_palette[pid] = (28, 58, 88)
            else:
                id_palette[pid] = (16, 34, 54)
            continue
        owner = prov_owner.get(pid, "")
        c = colors.get(owner) or fallback_color(owner) if owner else (95, 95, 90)
        id_palette[pid] = (min(255, int(c[0] * 1.04)), min(255, int(c[1] * 1.04)), min(255, int(c[2] * 1.04)))

    out = id_palette[ids]
    # 用高度图做轻量明暗，保留地形感
    try:
        hm = Image.open(os.path.join(args.map_dir, "heightmap.bmp")).convert("L")
        h = np.asarray(hm.resize((W, H))).astype(np.float32) / 255.0
        shade = 0.78 + 0.38 * h
        out = np.clip(out.astype(np.float32) * shade[:, :, None], 0, 255).astype(np.uint8)
    except Exception as e:
        print("heightmap skipped:", e)

    owner_lut = np.full(max_id, -1, dtype=np.int32)
    state_lut = np.full(max_id, -1, dtype=np.int32)
    tag_index = {}
    for pid in range(1, max_id):
        st = prov_state.get(pid)
        if st is not None:
            state_lut[pid] = st
        owner = prov_owner.get(pid, "")
        if owner:
            if owner not in tag_index:
                tag_index[owner] = len(tag_index)
            owner_lut[pid] = tag_index[owner]
    owner_ids = owner_lut[ids]
    state_ids = state_lut[ids]
    owner_border = np.zeros((H, W), dtype=bool)
    state_border = np.zeros((H, W), dtype=bool)
    for axis in (0, 1):
        diff_o = None
        diff_s = None
        if axis == 1:
            diff_o = owner_ids[:, :-1] != owner_ids[:, 1:]
            diff_s = state_ids[:, :-1] != state_ids[:, 1:]
        else:
            diff_o = owner_ids[:-1, :] != owner_ids[1:, :]
            diff_s = state_ids[:-1, :] != state_ids[1:, :]
        if axis == 1:
            owner_border[:, :-1] |= diff_o
            owner_border[:, 1:] |= diff_o
            state_border[:, :-1] |= diff_s
            state_border[:, 1:] |= diff_s
        else:
            owner_border[:-1, :] |= diff_o
            owner_border[1:, :] |= diff_o
            state_border[:-1, :] |= diff_s
            state_border[1:, :] |= diff_s
    # 国界深色，州界浅色
    out[state_border] = (out[state_border] * 0.72).astype(np.uint8)
    out[owner_border] = (out[owner_border] * 0.38).astype(np.uint8)
    img = Image.fromarray(out, "RGB")
    if args.width and args.width < W:
        h = int(H * args.width / W)
        img = img.resize((args.width, h), Image.LANCZOS)
    img.save(args.out, optimize=True)
    print("saved:", args.out, img.size)

    if args.assets_dir:
        os.makedirs(args.assets_dir, exist_ok=True)
        gw = args.game_width
        gh = int(H * gw / W)
        img.resize((gw, gh), Image.LANCZOS).save(
            os.path.join(args.assets_dir, "world.png"), optimize=True
        )
        lookup = np.zeros((H, W, 3), dtype=np.uint8)
        lookup[:, :, 0] = (ids & 255).astype(np.uint8)
        lookup[:, :, 1] = ((ids >> 8) & 255).astype(np.uint8)
        lookup[:, :, 2] = 255
        lw = args.lookup_width or gw
        lh = max(1, int(H * lw / W))
        Image.fromarray(lookup, "RGB").resize((lw, lh), Image.NEAREST).save(
            os.path.join(args.assets_dir, "lookup.png"), optimize=True
        )
        with gzip.open(os.path.join(args.assets_dir, "provinces.tsv.gz"), "wt",
                       encoding="utf-8", newline="\n") as f:
            f.write("id\tstate\towner\townerName\tstateName\tterrain\ttype\tvp\n")
            for pid in sorted(defs.keys()):
                if pid == 0:
                    continue
                d = defs[pid]
                sid = prov_state.get(pid, 0)
                st = states.get(sid, {})
                owner = prov_owner.get(pid, "")
                owner_name = loc.get(owner) or owner
                state_key = st.get("name") or f"STATE_{sid}"
                state_name = loc.get(state_key) or state_key
                f.write("\t".join([
                    str(pid), str(sid), owner, owner_name, state_name,
                    d["terrain"], d["type"], str(prov_vp.get(pid, 0))
                ]) + "\n")
        print("saved game assets:", args.assets_dir)


if __name__ == "__main__":
    main()
