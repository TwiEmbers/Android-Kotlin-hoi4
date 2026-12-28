#!/usr/bin/env python3
"""计算官方州在地图上的归一化中心点，用于地图上的部队计数牌。"""
import argparse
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
    ap.add_argument("--lookup", default="app/src/main/assets/hoi4_map/lookup.png")
    ap.add_argument("--out", default="app/src/main/assets/hoi4_world/state_centers.tsv.gz")
    args = ap.parse_args()

    defs = load_definitions(os.path.join(args.map_dir, "definition.csv"))
    states = load_states(args.states_dir)
    prov_state = {}
    for sid, st in states.items():
        for pid in st["provinces"]:
            prov_state[pid] = sid
    lut = np.zeros(max(defs.keys()) + 1, dtype=np.int32)
    for pid, sid in prov_state.items():
        if 0 <= pid < len(lut):
            lut[pid] = sid

    img = np.asarray(Image.open(args.lookup).convert("RGB")).astype(np.uint32)
    ids = img[:, :, 0] | (img[:, :, 1] << 8)
    state_ids = lut[ids]
    h, w = state_ids.shape
    flat = state_ids.ravel()
    nz = np.nonzero(flat > 0)[0]
    vals = flat[nz]
    ys, xs = np.divmod(nz, w)
    counts = np.bincount(vals, minlength=len(lut))
    sx = np.bincount(vals, weights=xs, minlength=len(lut))
    sy = np.bincount(vals, weights=ys, minlength=len(lut))

    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with gzip.open(args.out, "wt", encoding="utf-8", newline="\n") as f:
        f.write("id\tu\tv\n")
        for sid in sorted(states.keys()):
            if sid >= len(counts) or counts[sid] == 0:
                continue
            u = sx[sid] / counts[sid] / w
            v = 1.0 - sy[sid] / counts[sid] / h
            f.write(f"{sid}\t{u:.5f}\t{v:.5f}\n")
    print("centers saved:", args.out, "size", w, h)


if __name__ == "__main__":
    main()
