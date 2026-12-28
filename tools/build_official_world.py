#!/usr/bin/env python3
"""从官方 map / history / common / localisation 生成可加载的官方世界数据包。

输出到本地忽略目录 app/src/main/assets/hoi4_world/：
  countries.tsv.gz  全部国家标签、名称、颜色、首都、州数量
  states.tsv.gz     全部州：名称、所有者、核心、类别、地形、胜利点、省份列表
  provinces.tsv.gz  全部省份：所属州、所有者、地形、类型、胜利点
"""
import argparse
import gzip
import os
import re
import sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from import_hoi4 import load_locale  # noqa: E402
from import_hoi4_map import (  # noqa: E402
    load_country_colors,
    load_definitions,
    load_states,
    parse_tags,
)


def read_capitals(countries_dir):
    result = {}
    for root, _, names in os.walk(countries_dir):
        for name in names:
            if not name.endswith(".txt"):
                continue
            m = re.match(r"([A-Z0-9]{3})\s*[-_ ]", name)
            if not m:
                continue
            tag = m.group(1)
            try:
                src = open(os.path.join(root, name), encoding="utf-8-sig", errors="replace").read()
            except Exception:
                continue
            cap = re.search(r"(?m)^\s*capital\s*=\s*(\d+)", src)
            if cap:
                result[tag] = int(cap.group(1))
    return result


def state_terrain(st, defs):
    counts = Counter()
    for pid in st["provinces"]:
        d = defs.get(pid)
        if d and d["type"] == "land":
            counts[d["terrain"]] += 1
    if not counts:
        return ""
    return counts.most_common(1)[0][0]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--map-dir", default="/tmp/hoi4map")
    ap.add_argument("--root", default="/tmp/hoi4root")
    ap.add_argument("--loc-dir", default="/tmp/hoi4import/localisation/simp_chinese")
    ap.add_argument("--out", default="app/src/main/assets/hoi4_world")
    args = ap.parse_args()

    out_dir = args.out
    os.makedirs(out_dir, exist_ok=True)
    defs = load_definitions(os.path.join(args.map_dir, "definition.csv"))
    states = load_states(os.path.join(args.root, "history", "states"))
    tags = parse_tags(os.path.join(args.root, "common", "country_tags", "00_countries.txt"))
    colors = load_country_colors(os.path.join(args.root, "common", "countries"), tags)
    capitals = read_capitals(os.path.join(args.root, "history", "countries"))
    loc = load_locale(args.loc_dir)

    prov_state = {}
    prov_owner = {}
    prov_vp = {}
    for sid, st in states.items():
        for pid in st["provinces"]:
            prov_state[pid] = sid
            prov_owner[pid] = st["owner"]
        for pid, value in st["vp"]:
            prov_vp[pid] = prov_vp.get(pid, 0) + value

    # 国家标签
    state_count = Counter()
    core_count = Counter()
    for st in states.values():
        if st["owner"]:
            state_count[st["owner"]] += 1
        for tag in st["cores"]:
            core_count[tag] += 1

    with gzip.open(os.path.join(out_dir, "countries.tsv.gz"), "wt",
                   encoding="utf-8", newline="\n") as f:
        f.write("tag\tname\tcolorR\tcolorG\tcolorB\tcapitalState\tstateCount\tcoreCount\n")
        for tag in sorted(tags.keys()):
            name = loc.get(tag) or loc.get("TAG_" + tag) or tag
            r, g, b = colors.get(tag, (90, 90, 90))
            f.write("\t".join([
                tag, name.replace("\t", " ").replace("\n", " "),
                str(r), str(g), str(b), str(capitals.get(tag, 0)),
                str(state_count.get(tag, 0)), str(core_count.get(tag, 0))
            ]) + "\n")

    with gzip.open(os.path.join(out_dir, "states.tsv.gz"), "wt",
                   encoding="utf-8", newline="\n") as f:
        f.write("id\tname\towner\tcores\tcategory\tterrain\tvp\tprovinces\n")
        for sid in sorted(states.keys()):
            st = states[sid]
            key = st.get("name") or f"STATE_{sid}"
            name = loc.get(key) or loc.get(f"STATE_{sid}") or key
            terrain = state_terrain(st, defs)
            vp_total = sum(v for _, v in st["vp"])
            f.write("\t".join([
                str(sid), name.replace("\t", " ").replace("\n", " "),
                st["owner"], ",".join(sorted(set(st["cores"]))),
                st["category"], terrain, str(vp_total),
                " ".join(str(p) for p in st["provinces"])
            ]) + "\n")

    with gzip.open(os.path.join(out_dir, "provinces.tsv.gz"), "wt",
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
            key = st.get("name") or f"STATE_{sid}"
            state_name = loc.get(key) or loc.get(f"STATE_{sid}") or key
            f.write("\t".join([
                str(pid), str(sid), owner, owner_name, state_name,
                d["terrain"], d["type"], str(prov_vp.get(pid, 0))
            ]) + "\n")

    with open(os.path.join(out_dir, "meta.txt"), "w", encoding="utf-8") as f:
        f.write("countries=%d\nowners=%d\nstates=%d\nprovinces=%d\n" % (
            len(tags), len({st["owner"] for st in states.values() if st["owner"]}),
            len(states), len([p for p in defs if p != 0])
        ))
    print("official world:", len(tags), "tags,", len(states), "states,",
          len([p for p in defs if p != 0]), "provinces,",
          len({st["owner"] for st in states.values() if st["owner"]}), "owners")


if __name__ == "__main__":
    main()
