#!/usr/bin/env python3
"""把用户自备的《钢铁雄心4》脚本与本地化文件转换成游戏内的原版资料库数据包。

用法:
    python3 tools/import_hoi4.py --input /path/to/hoi4_export

输入目录需要包含:
    localisation/simp_chinese/  localisation/english/
    events/  national_focus/  decisions/  （可选: scripted_effects 等）

输出:
    app/src/main/assets/hoi4/events.tsv.gz
    app/src/main/assets/hoi4/focuses.tsv.gz
    app/src/main/assets/hoi4/decisions.tsv.gz

注意：此脚本只应在用户本机运行；原始官方文件不要提交进仓库。
"""
import argparse
import gzip
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "hoi4")

MARKERS = {
    "complete_effect", "remove_effect", "available", "visible", "allowed",
    "fire_only_once", "days_re_enable", "days_mission_timeout",
    "target_trigger", "target_root_trigger", "scripted_trigger",
    "target_array", "targets", "is_targeted", "targets_dynamic",
    "on_remove", "ai_will_do", "cost", "icon", "picture", "priority",
    "cancel_trigger", "remove_trigger"
}

EVENT_KEYS = {
    "country_event", "news_event", "state_event", "unit_leader_event",
    "operative_leader_event"
}


def clean_loc_text(text):
    text = text.replace('\\"', '"').replace("\\n", " ").replace("\\t", " ")
    text = re.sub(r"\u00a7[A-Za-z!]", "", text)
    text = re.sub(r"£[A-Za-z0-9_]+", "", text)
    text = re.sub(r"\$[A-Za-z0-9_.]+?\$", "", text)
    text = text.replace("\r", " ").replace("\n", " ").replace("\t", " ")
    return re.sub(r"\s+", " ", text).strip()


def load_locale(lang_dir):
    keys = {}
    if not os.path.isdir(lang_dir):
        return keys
    for name in sorted(os.listdir(lang_dir)):
        if not name.endswith(".yml"):
            continue
        path = os.path.join(lang_dir, name)
        try:
            src = open(path, encoding="utf-8-sig", errors="replace").read()
        except Exception:
            continue
        for line in src.splitlines():
            line = line.lstrip("\ufeff")
            if not line.strip() or line.lstrip().startswith("#"):
                continue
            m = re.match(r'^\s*([A-Za-z0-9_.\-@]+):[0-9]*\s*"(.*)"\s*$', line)
            if not m:
                continue
            keys[m.group(1)] = clean_loc_text(m.group(2))
    return keys


def strip_comments(src):
    return re.sub(
        r'"(?:[^"\\]|\\.)*"|#[^\n]*',
        lambda m: m.group(0) if m.group(0).startswith('"') else "",
        src
    )


TOKEN_RE = re.compile(r'"(?:[^"\\]|\\.)*"|[{}]|=|[^\s{}=]+')


def tokenize(src):
    src = strip_comments(src.lstrip("\ufeff"))
    out = []
    for tok in TOKEN_RE.findall(src):
        if tok.startswith('"') and tok.endswith('"'):
            out.append(tok[1:-1].replace('\\"', '"'))
        else:
            out.append(tok)
    return out


def parse_block(tokens, i):
    items = []
    n = len(tokens)
    while i < n:
        tok = tokens[i]
        if tok == "}":
            return items, i + 1
        if tok == "{" or tok == "=":
            i += 1
            continue
        key = tok
        i += 1
        if i < n and tokens[i] == "=":
            i += 1
            if i >= n:
                break
            if tokens[i] == "{":
                val, i = parse_block(tokens, i + 1)
            else:
                val = tokens[i]
                i += 1
            items.append((key, val))
        else:
            items.append((key, None))
    return items, i


def parse_file(path):
    try:
        src = open(path, encoding="utf-8-sig", errors="replace").read()
    except Exception:
        return [], {}
    tokens = tokenize(src)
    items, _ = parse_block(tokens, 0)
    variables = {}
    for k, v in items:
        if k.startswith("@") and isinstance(v, str):
            variables[k] = v
    return items, variables


def val(node, key, default=None):
    for k, v in node:
        if k == key:
            return v
    return default


def vals(node, key):
    return [v for k, v in node if k == key]


def block_strings(node, keys):
    out = []
    for k, v in node:
        if k in keys:
            if isinstance(v, str):
                out.append(v)
            elif isinstance(v, list):
                for kk, vv in v:
                    if kk in keys and isinstance(vv, str):
                        out.append(vv)
    return out


def text_for(key, loc_simp, loc_fallback):
    if not key:
        return ""
    return loc_simp.get(key) or loc_fallback.get(key) or ""


def resolve_var(v, variables):
    if isinstance(v, str) and v.startswith("@"):
        return variables.get(v, v)
    return v


def collect_events(events_dir, loc_simp, loc_fallback):
    entries = {}
    for dirpath, _, files in os.walk(events_dir):
        for fn in sorted(files):
            if not fn.endswith(".txt"):
                continue
            path = os.path.join(dirpath, fn)
            rel = os.path.relpath(path, events_dir)
            items, _ = parse_file(path)
            for key, value in items:
                if key not in EVENT_KEYS or not isinstance(value, list):
                    continue
                eid = val(value, "id")
                if not isinstance(eid, str) or not eid:
                    continue
                title_keys = []
                for tv in vals(value, "title"):
                    if isinstance(tv, str):
                        title_keys.append(tv)
                    elif isinstance(tv, list):
                        title_keys.extend(block_strings(tv, {"text"}))
                desc_keys = []
                for dv in vals(value, "desc"):
                    if isinstance(dv, str):
                        desc_keys.append(dv)
                    elif isinstance(dv, list):
                        desc_keys.extend(block_strings(dv, {"text", "desc"}))
                title = ""
                for k in title_keys:
                    title = text_for(k, loc_simp, loc_fallback)
                    if title:
                        break
                if not title:
                    title = eid
                descs = []
                for k in desc_keys:
                    t = text_for(k, loc_simp, loc_fallback)
                    if t and t not in descs:
                        descs.append(t)
                options = []
                for ov in vals(value, "option"):
                    if not isinstance(ov, list):
                        continue
                    name_keys = []
                    for nv in vals(ov, "name"):
                        if isinstance(nv, str):
                            name_keys.append(nv)
                        elif isinstance(nv, list):
                            name_keys.extend(block_strings(nv, {"text"}))
                    name = ""
                    for k in name_keys:
                        name = text_for(k, loc_simp, loc_fallback)
                        if name:
                            break
                    if name:
                        options.append(name)
                entries[eid] = {
                    "id": eid,
                    "title": title,
                    "desc": "\n\n".join(descs),
                    "options": " || ".join(options),
                    "source": rel.replace("\\", "/"),
                }
    return entries


def find_tags(node):
    tags = []
    if isinstance(node, list):
        for k, v in node:
            if k == "tag" and isinstance(v, str) and re.fullmatch(r"[A-Z0-9]{3}", v) and v not in tags:
                tags.append(v)
            else:
                for t in find_tags(v):
                    if t not in tags:
                        tags.append(t)
    return tags


def collect_tree_focuses(focus_tree, tree_id, tags, src, loc_simp, loc_fallback, variables, entries):
    # 提取 focus_tree 内所有 focus = { ... }
    for k, v in focus_tree:
        if k == "focus" and isinstance(v, list):
            parse_focus(v, tree_id, tags, src, loc_simp, loc_fallback, variables, entries)
        elif isinstance(v, list) and k in ("branch",):
            collect_tree_focuses(v, tree_id, tags, src, loc_simp, loc_fallback, variables, entries)


def parse_focus(node, tree_id, tags, src, loc_simp, loc_fallback, variables, entries):
    fid = val(node, "id")
    if not isinstance(fid, str) or not fid:
        return
    name = text_for(fid, loc_simp, loc_fallback)
    if not name:
        name = fid
    desc = text_for(fid + "_desc", loc_simp, loc_fallback)
    prereqs = []
    exclusive = []
    for k, v in node:
        if k in ("prerequisite", "mutually_exclusive") and isinstance(v, list):
            for kk, vv in v:
                if kk == "focus" and isinstance(vv, str):
                    (prereqs if k == "prerequisite" else exclusive).append(vv)
    cost = val(node, "cost")
    cost = resolve_var(cost, variables) if isinstance(cost, str) else cost
    try:
        cost_num = float(cost)
    except Exception:
        cost_num = 10.0
    days = int(round(cost_num * 7))
    entries[fid] = {
        "id": fid,
        "name": name,
        "desc": desc,
        "prereqs": ",".join(prereqs),
        "exclusive": ",".join(exclusive),
        "days": str(days),
        "tags": ",".join(tags),
        "tree": tree_id,
        "source": src,
    }


def collect_focuses(focus_dir, loc_simp, loc_fallback):
    entries = {}
    for fn in sorted(os.listdir(focus_dir)):
        if not fn.endswith(".txt"):
            continue
        path = os.path.join(focus_dir, fn)
        items, variables = parse_file(path)
        for key, value in items:
            if not isinstance(value, list):
                continue
            if key == "focus_tree":
                tree_id = val(value, "id") or os.path.splitext(fn)[0]
                if not isinstance(tree_id, str):
                    tree_id = os.path.splitext(fn)[0]
                tags = []
                for cv in vals(value, "country"):
                    for t in find_tags(cv):
                        if t not in tags:
                            tags.append(t)
                for t in find_tags([(k, v) for k, v in value if k == "allowed"]):
                    if t not in tags:
                        tags.append(t)
                collect_tree_focuses(value, tree_id, tags, fn, loc_simp, loc_fallback, variables, entries)
            elif key in ("shared_focus", "joint_focus"):
                tags = []
                tree_id = "shared:" + os.path.splitext(fn)[0]
                # joint_focus 有时带 tag 条件，但来源可能是多国共享，先不强行归国
                parse_focus(value, tree_id, tags, fn, loc_simp, loc_fallback, variables, entries)
    return entries


def collect_decisions(decisions_dir, loc_simp, loc_fallback):
    entries = {}
    for dirpath, _, files in os.walk(decisions_dir):
        for fn in sorted(files):
            if not fn.endswith(".txt"):
                continue
            path = os.path.join(dirpath, fn)
            rel = os.path.relpath(path, decisions_dir)
            items, _ = parse_file(path)
            for cat_id, cat in items:
                if not isinstance(cat, list):
                    continue
                if cat_id in ("operations",):
                    continue
                cat_title = text_for(cat_id, loc_simp, loc_fallback) or cat_id
                for did, block in cat:
                    if did in MARKERS or not isinstance(block, list):
                        continue
                    keys = {k for k, _ in block}
                    if not (keys & MARKERS):
                        continue
                    # 只把看起来像决议的块收进来
                    if not (keys & {"complete_effect", "available", "allowed", "visible"}):
                        continue
                    title = text_for(did, loc_simp, loc_fallback) or did
                    desc = text_for(did + "_desc", loc_simp, loc_fallback)
                    entries[did] = {
                        "id": did,
                        "title": title,
                        "desc": desc,
                        "category": cat_id,
                        "categoryName": cat_title,
                        "source": rel.replace("\\", "/"),
                    }
    return entries


def write_tsv(path, header, rows):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wt", encoding="utf-8", newline="\n", compresslevel=9) as f:
        f.write("\t".join(header) + "\n")
        for row in rows:
            f.write("\t".join(str(row.get(h, "")).replace("\t", " ").replace("\n", " ") for h in header) + "\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", required=True)
    args = ap.parse_args()
    base = os.path.abspath(args.input)
    loc_simp = load_locale(os.path.join(base, "localisation", "simp_chinese"))
    loc_en = load_locale(os.path.join(base, "localisation", "english"))
    print("localisation simp:", len(loc_simp), "english:", len(loc_en))

    events = collect_events(os.path.join(base, "events"), loc_simp, loc_en)
    print("events:", len(events))
    write_tsv(
        os.path.join(OUT_DIR, "events.tsv.gz"),
        ["id", "title", "desc", "options", "source"],
        sorted(events.values(), key=lambda x: x["id"])
    )

    focuses = collect_focuses(os.path.join(base, "national_focus"), loc_simp, loc_en)
    print("focuses:", len(focuses))
    write_tsv(
        os.path.join(OUT_DIR, "focuses.tsv.gz"),
        ["id", "name", "desc", "prereqs", "exclusive", "days", "tags", "tree", "source"],
        sorted(focuses.values(), key=lambda x: x["id"])
    )

    decisions = collect_decisions(os.path.join(base, "decisions"), loc_simp, loc_en)
    print("decisions:", len(decisions))
    write_tsv(
        os.path.join(OUT_DIR, "decisions.tsv.gz"),
        ["id", "title", "desc", "category", "categoryName", "source"],
        sorted(decisions.values(), key=lambda x: x["id"])
    )
    print("output:", OUT_DIR)


if __name__ == "__main__":
    main()
