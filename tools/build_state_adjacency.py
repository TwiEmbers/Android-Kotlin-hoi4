#!/usr/bin/env python3
"""从官方省份地图和 history/states 生成州邻接表。"""
import argparse
import csv
import gzip
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from import_hoi4_map import load_definitions, load_states  # noqa: E402


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--map-dir", default="/tmp/hoi4map")
    ap.add_argument("--states-dir", default="/tmp/hoi4root/history/states")
    ap.add_argument("--out", default="app/src/main/assets/hoi4_world/state_adjacency.tsv.gz")
    args = ap.parse_args()

    defs = load_definitions(os.path.join(args.map_dir, "definition.csv"))
    states = load_states(args.states_dir)
    prov_state = {}
    for sid, st in states.items():
        for pid in st["provinces"]:
            prov_state[pid] = sid

    img = Image.open(os.path.join(args.map_dir, "provinces.bmp")).convert("RGB")
    arr = np.asarray(img).astype(np.uint32)
    packed = (arr[:, :, 0] << 16) | (arr[:, :, 1] << 8) | arr[:, :, 2]
    color_to_id = {}
    for pid, d in defs.items():
        color_to_id[(d["color"][0] << 16) | (d["color"][1] << 8) | d["color"][2]] = pid
    uniq, inv = np.unique(packed, return_inverse=True)
    lut = np.zeros(len(uniq), dtype=np.int32)
    for i, c in enumerate(uniq):
        lut[i] = color_to_id.get(int(c), 0)
    ids = lut[inv].reshape(arr.shape[:2])

    state_lut = np.zeros(max(defs.keys()) + 1, dtype=np.int32)
    for pid, sid in prov_state.items():
        if 0 <= pid < len(state_lut):
            state_lut[pid] = sid
    state_ids = state_lut[ids]
    adj = set()

    for axis in (0, 1):
        if axis == 1:
            a = state_ids[:, :-1]
            b = state_ids[:, 1:]
        else:
            a = state_ids[:-1, :]
            b = state_ids[1:, :]
        mask = (a > 0) & (b > 0) & (a != b)
        if not mask.any():
            continue
        low = np.minimum(a[mask], b[mask])
        high = np.maximum(a[mask], b[mask])
        pairs = np.unique(np.stack([low, high], axis=1), axis=0)
        for x, y in pairs:
            adj.add((int(x), int(y)))

    # 官方跨海/海峡连接
    csv_path = os.path.join(args.map_dir, "adjacencies.csv")
    if os.path.exists(csv_path):
        with open(csv_path, encoding="utf-8-sig", errors="replace") as f:
            reader = csv.reader(f, delimiter=";")
            header = next(reader, None)
            for row in reader:
                if len(row) < 3:
                    continue
                try:
                    p1, p2 = int(row[0]), int(row[1])
                except Exception:
                    continue
                s1, s2 = prov_state.get(p1, 0), prov_state.get(p2, 0)
                if s1 > 0 and s2 > 0 and s1 != s2:
                    adj.add((min(s1, s2), max(s1, s2)))

    neighbors = {}
    for a, b in adj:
        neighbors.setdefault(a, set()).add(b)
        neighbors.setdefault(b, set()).add(a)
    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with gzip.open(args.out, "wt", encoding="utf-8", newline="\n") as f:
        f.write("state\tneighbors\n")
        for sid in sorted(states.keys()):
            ns = sorted(neighbors.get(sid, set()))
            f.write(f"{sid}\t{','.join(str(x) for x in ns)}\n")
    print("states:", len(states), "edges:", len(adj),
          "states with neighbors:", len(neighbors), "saved:", args.out)


if __name__ == "__main__":
    main()
