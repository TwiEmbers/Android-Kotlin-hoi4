#!/usr/bin/env python3
"""使用 Natural Earth 真实国界生成更精细的欧洲/北非省份地图。
输出：
- tools/map_data.json（供绘图脚本与检查使用）
- app/src/main/java/com/honggezinezi/hoi4/game/MapGeometry.kt
依赖：shapely；首次运行会下载 ne_50m_admin_0_countries.geojson 到 /tmp。
"""
import os
import json
import math
import urllib.request
import shapely
from shapely.geometry import shape, box, MultiPoint, Polygon, MultiPolygon, LineString
from shapely.ops import unary_union, transform, nearest_points
from shapely import voronoi_polygons

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GEOJSON = "/tmp/ne_countries.geojson"
URL = "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/ne_50m_admin_0_countries.geojson"
KOTLIN = os.path.join(ROOT, "app/src/main/java/com/honggezinezi/hoi4/game/MapGeometry.kt")
DATA_JSON = os.path.join(ROOT, "tools/map_data.json")

LON_MIN, LON_MAX = -12.0, 48.0
LAT_MIN, LAT_MAX = 24.0, 63.4
SX = 1000.0 / (LON_MAX - LON_MIN)
SY = 640.0 / (LAT_MAX - LAT_MIN)
OX = -LON_MIN * SX
OY = -LAT_MIN * SY
BOX = box(0, 0, 1000, 640)


def city(name, lon, lat, terrain, vp, capital=False, units=None):
    return dict(name=name, lon=lon, lat=lat, terrain=terrain, vp=vp,
                capital=capital, units=units or [])


# tag, country codes in Natural Earth, cities/provinces of this region
REGIONS = [
    ("GER", ["DEU"], [
        city("柏林", 13.40, 52.52, "URBAN", 25, True, [("INF", 3), ("ARMOR", 1)]),
        city("莱茵兰", 6.96, 50.94, "URBAN", 15, False, [("INF", 2)]),
        city("慕尼黑", 11.58, 48.14, "HILLS", 10),
    ]),
    ("FRA", ["FRA"], [
        city("巴黎", 2.35, 48.86, "URBAN", 20, True, [("INF", 2)]),
        city("里昂", 4.84, 45.76, "HILLS", 8, False, [("INF", 1)]),
        city("马赛", 5.37, 43.30, "PLAINS", 8, False, [("INF", 1)]),
        city("波尔多", -0.58, 44.84, "FOREST", 6),
    ]),
    ("FRA", ["DZA"], [
        city("阿尔及尔", 3.06, 36.75, "DESERT", 6, False, [("INF", 1)]),
    ]),
    ("ENG", ["GBR"], [
        city("伦敦", -0.13, 51.51, "URBAN", 20, True, [("INF", 3)]),
        city("爱丁堡", -3.19, 55.95, "HILLS", 8, False, [("INF", 1)]),
    ]),
    ("ENG", ["EGY"], [
        city("开罗", 31.24, 30.04, "DESERT", 8, False, [("INF", 1)]),
    ]),
    ("SOV", ["RUS", "BLR", "UKR", "GEO", "ARM", "AZE"], [
        city("莫斯科", 37.62, 55.75, "URBAN", 25, True, [("INF", 4), ("ARMOR", 2)]),
        city("明斯克", 27.56, 53.90, "FOREST", 10, False, [("INF", 2)]),
        city("基辅", 30.52, 50.45, "PLAINS", 12, False, [("INF", 2)]),
        city("列宁格勒", 30.32, 59.94, "FOREST", 12, False, [("INF", 1)]),
        city("顿河畔罗斯托夫", 39.72, 47.24, "PLAINS", 8, False, [("INF", 1)]),
        city("利沃夫", 24.03, 49.84, "HILLS", 6),
        city("加里宁格勒", 20.51, 54.71, "PLAINS", 4),
        city("格罗德诺", 23.83, 53.68, "FOREST", 4),
    ]),
    ("ITA", ["ITA"], [
        city("罗马", 12.50, 41.90, "URBAN", 18, True, [("INF", 2)]),
        city("米兰", 9.19, 45.46, "HILLS", 10, False, [("INF", 1)]),
        city("威尼斯", 12.33, 45.44, "PLAINS", 7),
        city("那不勒斯", 14.27, 40.85, "MOUNTAIN", 8, False, [("INF", 1)]),
    ]),
    ("ITA", ["LBY"], [
        city("的黎波里", 13.19, 32.89, "DESERT", 5, False, [("INF", 1)]),
    ]),
    ("POL", ["POL"], [
        city("华沙", 21.01, 52.23, "PLAINS", 15, True, [("INF", 3)]),
        city("克拉科夫", 19.94, 50.06, "HILLS", 8),
        city("波兹南", 16.93, 52.41, "PLAINS", 6),
    ]),
    ("SPA", ["ESP"], [
        city("马德里", -3.70, 40.42, "HILLS", 10, True, [("INF", 2)]),
        city("巴塞罗那", 2.17, 41.39, "PLAINS", 8),
    ]),
    ("POR", ["PRT"], [city("里斯本", -9.14, 38.72, "PLAINS", 5, True, [("INF", 1)])]),
    ("IRE", ["IRL"], [city("都柏林", -6.26, 53.35, "PLAINS", 5, True, [("INF", 1)])]),
    ("NET", ["NLD"], [city("阿姆斯特丹", 4.90, 52.37, "PLAINS", 6, True, [("INF", 1)])]),
    ("BEL", ["BEL", "LUX"], [city("布鲁塞尔", 4.35, 50.85, "PLAINS", 6, True, [("INF", 1)])]),
    ("DEN", ["DNK"], [city("哥本哈根", 12.57, 55.68, "PLAINS", 6, True, [("INF", 1)])]),
    ("NOR", ["NOR"], [
        city("奥斯陆", 10.75, 59.91, "MOUNTAIN", 6, True, [("INF", 1)]),
        city("卑尔根", 5.32, 60.39, "MOUNTAIN", 4),
    ]),
    ("SWE", ["SWE"], [
        city("斯德哥尔摩", 18.07, 59.33, "FOREST", 8, True, [("INF", 1)]),
        city("哥德堡", 11.97, 57.71, "FOREST", 5),
    ]),
    ("FIN", ["FIN"], [city("赫尔辛基", 24.94, 60.17, "FOREST", 6, True, [("INF", 1)])]),
    ("CZE", ["CZE", "SVK"], [
        city("布拉格", 14.42, 50.09, "HILLS", 10, True, [("INF", 1)]),
        city("布拉迪斯拉发", 17.11, 48.15, "HILLS", 6),
    ]),
    ("AUT", ["AUT"], [city("维也纳", 16.37, 48.21, "MOUNTAIN", 10, True, [("INF", 1)])]),
    ("HUN", ["HUN"], [city("布达佩斯", 19.04, 47.50, "PLAINS", 10, True, [("INF", 1)])]),
    ("YUG", ["SVN", "HRV", "BIH", "SRB", "MNE", "MKD", "KOS"], [
        city("贝尔格莱德", 20.46, 44.79, "HILLS", 8, True, [("INF", 1)]),
        city("萨格勒布", 15.98, 45.81, "HILLS", 6),
    ]),
    ("ROM", ["ROU", "MDA"], [
        city("布加勒斯特", 26.10, 44.43, "PLAINS", 10, True, [("INF", 1)]),
        city("克卢日", 23.60, 46.77, "MOUNTAIN", 5),
    ]),
    ("BUL", ["BGR"], [city("索非亚", 23.32, 42.70, "HILLS", 8, True, [("INF", 1)])]),
    ("GRE", ["GRC"], [city("雅典", 23.73, 37.98, "MOUNTAIN", 6, True, [("INF", 1)])]),
    ("TUR", ["TUR"], [
        city("安卡拉", 32.85, 39.93, "MOUNTAIN", 8, True, [("INF", 1)]),
        city("伊斯坦布尔", 28.98, 41.01, "URBAN", 10),
    ]),
    ("BAL", ["EST", "LVA", "LTU"], [
        city("里加", 24.10, 56.95, "FOREST", 5, True, [("INF", 1)]),
        city("塔林", 24.75, 59.44, "FOREST", 4),
    ]),
    ("SWI", ["CHE"], [city("伯尔尼", 7.45, 46.95, "MOUNTAIN", 8, True, [("INF", 1)])]),
    ("ALB", ["ALB"], [city("地拉那", 19.82, 41.33, "MOUNTAIN", 4, True, [("INF", 1)])]),
]

# 在原 55 省基础上扩充次级区域，同时保持原有省份名称、首都、初始部队不变。
# key 是 REGIONS 的下标，避免同一国家不同海外领地互相混入。
EXTRA_CITIES = {
    0: [  # 德国
        city("汉堡", 9.99, 53.55, "PLAINS", 6),
        city("汉诺威", 9.73, 52.37, "PLAINS", 5),
        city("法兰克福", 8.68, 50.11, "PLAINS", 6),
        city("斯图加特", 9.18, 48.78, "HILLS", 5),
        city("德累斯顿", 13.74, 51.05, "HILLS", 5),
        city("纽伦堡", 11.08, 49.45, "HILLS", 4),
    ],
    1: [  # 法国本土
        city("里尔", 3.06, 50.63, "PLAINS", 5),
        city("南特", -1.55, 47.22, "PLAINS", 4),
        city("图卢兹", 1.44, 43.60, "PLAINS", 4),
        city("第戎", 5.04, 47.32, "HILLS", 4),
        city("斯特拉斯堡", 7.75, 48.58, "FOREST", 5),
        city("鲁昂", 1.10, 49.44, "PLAINS", 4),
    ],
    2: [  # 法属阿尔及利亚
        city("奥兰", -0.64, 35.70, "DESERT", 4),
        city("君士坦丁", 6.61, 36.36, "DESERT", 3),
    ],
    3: [  # 英国本土
        city("曼彻斯特", -2.24, 53.48, "URBAN", 6),
        city("伯明翰", -1.90, 52.48, "URBAN", 6),
        city("格拉斯哥", -4.25, 55.86, "HILLS", 5),
        city("利物浦", -2.99, 53.41, "URBAN", 5),
        city("布里斯托", -2.59, 51.45, "PLAINS", 4),
        city("纽卡斯尔", -1.61, 54.98, "PLAINS", 4),
    ],
    4: [  # 埃及
        city("亚历山大", 29.92, 31.20, "DESERT", 5),
        city("苏伊士", 32.55, 29.97, "DESERT", 3),
        city("阿斯旺", 32.90, 24.09, "DESERT", 2),
    ],
    5: [  # 苏联
        city("哈尔科夫", 36.23, 49.99, "PLAINS", 7),
        city("敖德萨", 30.73, 46.48, "PLAINS", 6),
        city("斯大林格勒", 44.51, 48.71, "PLAINS", 8),
        city("斯摩棱斯克", 32.05, 54.78, "FOREST", 5),
        city("沃罗涅日", 39.20, 51.66, "PLAINS", 5),
        city("雅罗斯拉夫尔", 39.87, 57.63, "FOREST", 4),
        city("库尔斯克", 36.19, 51.73, "PLAINS", 4),
        city("塞瓦斯托波尔", 33.53, 44.62, "HILLS", 5),
        city("埃里温", 44.51, 40.18, "MOUNTAIN", 4),
        city("第比利斯", 44.79, 41.72, "MOUNTAIN", 4),
        city("布列斯特", 23.69, 52.10, "FOREST", 4),
        city("戈梅利", 30.98, 52.43, "FOREST", 3),
        city("顿涅茨克", 37.80, 48.00, "PLAINS", 5),
        city("利佩茨克", 39.57, 52.61, "PLAINS", 4),
    ],
    6: [  # 意大利本土
        city("都灵", 7.69, 45.07, "PLAINS", 6),
        city("热那亚", 8.93, 44.41, "HILLS", 5),
        city("博洛尼亚", 11.34, 44.49, "PLAINS", 5),
        city("佛罗伦萨", 11.26, 43.77, "HILLS", 5),
        city("巴里", 16.87, 41.12, "PLAINS", 4),
        city("巴勒莫", 13.36, 38.12, "HILLS", 4),
    ],
    7: [  # 利比亚
        city("班加西", 20.07, 32.12, "DESERT", 5),
        city("托布鲁克", 23.96, 32.08, "DESERT", 3),
    ],
    8: [  # 波兰
        city("格但斯克", 18.65, 54.35, "PLAINS", 5),
        city("弗罗茨瓦夫", 17.03, 51.11, "PLAINS", 5),
        city("罗兹", 19.46, 51.76, "PLAINS", 5),
        city("卢布林", 22.57, 51.25, "PLAINS", 4),
    ],
    9: [  # 西班牙
        city("塞维利亚", -5.98, 37.39, "PLAINS", 6),
        city("瓦伦西亚", -0.38, 39.47, "PLAINS", 5),
        city("毕尔巴鄂", -2.93, 43.26, "HILLS", 4),
        city("萨拉戈萨", -0.88, 41.65, "HILLS", 4),
        city("拉科鲁尼亚", -8.41, 43.36, "HILLS", 4),
    ],
    10: [city("波尔图", -8.61, 41.15, "PLAINS", 5)],
    11: [
        city("科克", -8.47, 51.90, "PLAINS", 4),
        city("戈尔韦", -9.05, 53.27, "PLAINS", 3),
    ],
    12: [city("鹿特丹", 4.48, 51.92, "PLAINS", 5)],
    13: [
        city("安特卫普", 4.40, 51.22, "PLAINS", 5),
        city("列日", 5.57, 50.63, "HILLS", 4),
    ],
    14: [city("奥胡斯", 10.20, 56.16, "PLAINS", 4)],
    15: [
        city("特隆赫姆", 10.40, 63.30, "MOUNTAIN", 4),
        city("斯塔万格", 5.73, 58.97, "MOUNTAIN", 4),
    ],
    16: [
        city("马尔默", 13.00, 55.60, "PLAINS", 5),
        city("乌普萨拉", 17.64, 59.86, "FOREST", 4),
    ],
    17: [
        city("图尔库", 22.27, 60.45, "FOREST", 5),
        city("坦佩雷", 23.76, 61.50, "FOREST", 4),
    ],
    18: [
        city("布尔诺", 16.61, 49.20, "HILLS", 5),
        city("俄斯特拉发", 18.29, 49.83, "HILLS", 4),
        city("科希策", 21.26, 48.72, "HILLS", 4),
    ],
    19: [
        city("格拉茨", 15.44, 47.07, "MOUNTAIN", 5),
        city("因斯布鲁克", 11.40, 47.27, "MOUNTAIN", 4),
    ],
    20: [
        city("德布勒森", 21.63, 47.53, "PLAINS", 4),
        city("塞格德", 20.15, 46.25, "PLAINS", 4),
    ],
    21: [
        city("萨拉热窝", 18.41, 43.86, "HILLS", 5),
        city("卢布尔雅那", 14.51, 46.06, "HILLS", 4),
        city("斯科普里", 21.43, 42.00, "HILLS", 4),
        city("斯普利特", 16.44, 43.51, "HILLS", 4),
    ],
    22: [
        city("雅西", 27.60, 47.16, "PLAINS", 5),
        city("蒂米什瓦拉", 21.23, 45.75, "PLAINS", 4),
        city("康斯坦察", 28.63, 44.18, "PLAINS", 4),
    ],
    23: [
        city("普罗夫迪夫", 24.75, 42.15, "HILLS", 4),
        city("瓦尔纳", 27.91, 43.21, "PLAINS", 4),
    ],
    24: [
        city("塞萨洛尼基", 22.94, 40.64, "HILLS", 5),
        city("帕特雷", 21.73, 38.25, "MOUNTAIN", 3),
    ],
    25: [
        city("伊兹密尔", 27.14, 38.42, "PLAINS", 5),
        city("布尔萨", 29.06, 40.19, "HILLS", 4),
        city("阿达纳", 35.32, 37.00, "PLAINS", 4),
        city("特拉布宗", 39.72, 41.00, "MOUNTAIN", 3),
    ],
    26: [
        city("维尔纽斯", 25.28, 54.69, "FOREST", 5),
        city("考纳斯", 23.90, 54.90, "FOREST", 4),
        city("塔尔图", 26.72, 58.38, "FOREST", 3),
    ],
    27: [
        city("苏黎世", 8.54, 47.37, "MOUNTAIN", 5),
        city("日内瓦", 6.14, 46.20, "MOUNTAIN", 4),
    ],
    28: [city("都拉斯", 19.45, 41.32, "PLAINS", 3)],
}

for _idx, _extra in EXTRA_CITIES.items():
    REGIONS[_idx][2].extend(_extra)

# 远距离海上通道（省份名）
SEA_LINKS = [
    ("伦敦", "开罗"),
    ("都柏林", "伦敦"),
    ("马赛", "阿尔及尔"),
    ("巴塞罗那", "阿尔及尔"),
    ("那不勒斯", "的黎波里"),
    ("雅典", "开罗"),
    ("塔林", "赫尔辛基"),
    ("斯德哥尔摩", "塔林"),
    ("那不勒斯", "雅典"),
    ("伊斯坦布尔", "雅典"),
    ("伦敦", "奥斯陆"),
    ("伦敦", "巴黎"),
    ("伦敦", "阿姆斯特丹"),
]

if not os.path.exists(GEOJSON):
    urllib.request.urlretrieve(URL, GEOJSON)

world = json.load(open(GEOJSON, encoding="utf-8"))
features = {}
for f in world["features"]:
    code = f["properties"].get("ADM0_A3")
    if not code:
        continue
    g = shape(f["geometry"])
    features[code] = g


def project(g):
    return transform(lambda x, y, z=None: (x * SX + OX, y * SY + OY), g)


def region_geom(codes):
    parts = [project(features[c]) for c in codes if c in features]
    if not parts:
        raise RuntimeError("missing codes " + str(codes))
    g = unary_union(parts).intersection(BOX)
    return g.buffer(0)


def extract_polygons(geom, simplify_tol=0.55, min_area=1.5):
    geom = geom.simplify(simplify_tol, preserve_topology=True)
    polys = []
    geoms = list(geom.geoms) if isinstance(geom, MultiPolygon) else [geom]
    for p in geoms:
        if not isinstance(p, Polygon) or p.is_empty:
            continue
        if p.area < min_area:
            continue
        coords = list(p.exterior.coords)
        if len(coords) < 4:
            continue
        pts = [[round(x, 1), round(y, 1)] for x, y in coords[:-1]]
        polys.append(pts)
    polys.sort(key=lambda pts: abs(polygon_area(pts)), reverse=True)
    return polys


def polygon_area(pts):
    a = 0.0
    for i in range(len(pts)):
        x1, y1 = pts[i]
        x2, y2 = pts[(i + 1) % len(pts)]
        a += x1 * y2 - x2 * y1
    return a / 2.0


provinces = []
prov_index_by_name = {}
prov_geoms = {}
capitals = {}
next_id = 0
for tag, codes, cities in REGIONS:
    geom = region_geom(codes)
    if len(cities) == 1:
        cell_geoms = [geom]
    else:
        pts = []
        for c in cities:
            lon, lat = c["lon"], c["lat"]
            pts.append((lon * SX + OX, lat * SY + OY))
        vcells = voronoi_polygons(MultiPoint(pts), extend_to=geom, ordered=True)
        cell_geoms = []
        for i, c in enumerate(cities):
            cell = vcells.geoms[i].intersection(geom)
            if cell.is_empty:
                # 保底：使用整个区域
                print("WARN empty Voronoi cell, fallback to whole region:", tag, c["name"])
                cell = geom
            cell_geoms.append(cell.buffer(0))
    for c, cell in zip(cities, cell_geoms):
        pid = next_id
        next_id += 1
        polys = extract_polygons(cell)
        if not polys:
            raise RuntimeError("empty province " + c["name"])
        provinces.append(dict(
            id=pid, name=c["name"], owner=tag, terrain=c["terrain"], vp=c["vp"],
            polygons=polys
        ))
        prov_index_by_name[c["name"]] = pid
        prov_geoms[pid] = cell
        if c["capital"]:
            capitals[tag] = pid

# ---------------------------------------------------------------- adjacency
n = len(provinces)
adjacency = set()
sea_edges = set()
# 用独立的 Natural Earth 陆地数据判断沿海省份，避免国界缝隙被当成海洋
LAND_GEOJSON = "/tmp/ne_land.geojson"
LAND_URL = "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/ne_50m_land.geojson"
if not os.path.exists(LAND_GEOJSON):
    urllib.request.urlretrieve(LAND_URL, LAND_GEOJSON)
land_data = json.load(open(LAND_GEOJSON, encoding="utf-8"))
LL_BOX = box(LON_MIN, LAT_MIN, LON_MAX, LAT_MAX)
land_parts = []
for lf in land_data["features"]:
    try:
        lg = shape(lf["geometry"]).intersection(LL_BOX)
        if lg.is_empty:
            continue
        clipped = project(lg).intersection(BOX)
        if not clipped.is_empty:
            land_parts.append(clipped)
    except Exception:
        pass
land_union = unary_union(land_parts).buffer(0)
ocean = BOX.difference(land_union)
coastal = {}
for i in range(n):
    coastal[i] = prov_geoms[i].distance(ocean) <= 1.2
for i in range(n):
    gi = prov_geoms[i]
    for j in range(i + 1, n):
        gj = prov_geoms[j]
        d = gi.distance(gj)
        if d <= 0.10:
            adjacency.add((i, j))
        elif d < 5.5 and coastal[i] and coastal[j] and provinces[i]["owner"] != provinces[j]["owner"]:
            # 仅当最近点连线大部分位于海上时才认为可以跨海
            pa, pb = nearest_points(gi, gj)
            line = LineString([pa, pb])
            if line.length > 0:
                sea_len = line.intersection(ocean).length
                if sea_len / line.length > 0.5:
                    sea_edges.add((i, j))

for a_name, b_name in SEA_LINKS:
    a = prov_index_by_name.get(a_name)
    b = prov_index_by_name.get(b_name)
    if a is None or b is None:
        print("WARN sea link missing", a_name, b_name)
        continue
    if a == b:
        continue
    key = (min(a, b), max(a, b))
    if key not in adjacency:
        sea_edges.add(key)

# 用陆地邻接覆盖同对的海上连接
sea_edges = {e for e in sea_edges if e not in adjacency}

# 每个省份至少有一条连接
connected = set()
for a, b in adjacency | sea_edges:
    connected.add(a)
    connected.add(b)
for i in range(n):
    if i in connected:
        continue
    nearest = min((j for j in range(n) if j != i), key=lambda j: prov_geoms[i].distance(prov_geoms[j]))
    key = (min(i, nearest), max(i, nearest))
    if key not in adjacency:
        sea_edges.add(key)
        print("WARN isolated province", provinces[i]["name"], "-> linked to", provinces[nearest]["name"])

# ---------------------------------------------------------------- neutral land
used_codes = set()
for _, codes, _ in REGIONS:
    used_codes.update(codes)
neutral = []
for code, g in features.items():
    if code in used_codes:
        continue
    try:
        clipped = project(g).intersection(BOX)
        if clipped.is_empty:
            continue
        neutral.extend(extract_polygons(clipped, 0.8, 3.0))
    except Exception:
        pass

# 给省界与海岸线加一点平滑扰动，避免 Voronoi 边界过于笔直；
# 同一个连续变换作用于全部多边形，保持邻接关系不变。
def warp_xy(x, y):
    dx = (5.5 * math.sin(y * 0.048) +
          3.0 * math.sin((x + y) * 0.075) +
          2.0 * math.sin(y * 0.15 + 0.7))
    dy = (5.5 * math.sin(x * 0.041 + 0.5) +
          3.0 * math.cos((x - y) * 0.07) +
          2.0 * math.cos(x * 0.125 + 1.2))
    return [round(max(0.0, min(1000.0, x + dx)), 1),
            round(max(0.0, min(640.0, y + dy)), 1)]


for p in provinces:
    p["polygons"] = [
        [warp_xy(x, y) for x, y in pts] for pts in p["polygons"]
    ]
neutral = [
    [warp_xy(x, y) for x, y in pts] for pts in neutral
]

names = [p["name"] for p in provinces]
if len(names) != len(set(names)):
    raise RuntimeError("duplicate province names")

data = dict(
    provinces=provinces,
    adjacency=sorted([list(e) for e in adjacency]),
    sea_edges=sorted([list(e) for e in sea_edges]),
    neutral_land=neutral,
    capitals=capitals,
)
with open(DATA_JSON, "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False)

# ---------------------------------------------------------------- Kotlin
def fnum(v):
    return f"{v:.1f}f"


lines = []
lines.append("package com.honggezinezi.hoi4.game")
lines.append("")
lines.append("/** 由 tools/generate_map.py 从 Natural Earth 真实国界生成，请勿手动编辑。 */")
lines.append("object MapGeometry {")
lines.append("    data class ProvinceData(")
lines.append("        val id: Int,")
lines.append("        val name: String,")
lines.append("        val owner: String,")
lines.append("        val terrain: String,")
lines.append("        val vp: Int,")
lines.append("        val polygons: List<FloatArray>")
lines.append("    )")
lines.append("")
lines.append("    private fun p(")
lines.append("        id: Int, name: String, owner: String, terrain: String, vp: Int,")
lines.append("        vararg polys: FloatArray")
lines.append("    ) = ProvinceData(id, name, owner, terrain, vp, polys.toList())")
lines.append("")


def poly_text(p):
    poly_texts = []
    for pts in p["polygons"]:
        vals = []
        for x, y in pts:
            vals.append(fnum(x))
            vals.append(fnum(y))
        poly_texts.append("floatArrayOf(" + ",".join(vals) + ")")
    return poly_texts


# JVM 单方法 64KB 限制：把省份拆成多个函数，避免 <clinit> 过大
province_chunks = []
current = []
current_points = 0
for p in provinces:
    pts_count = sum(len(pts) for pts in p["polygons"])
    if current and (current_points + pts_count > 900 or len(current) >= 30):
        province_chunks.append(current)
        current = []
        current_points = 0
    current.append(p)
    current_points += pts_count
if current:
    province_chunks.append(current)

for ci, chunk in enumerate(province_chunks):
    lines.append(f"    private fun provinces{ci}(): List<ProvinceData> = listOf(")
    for p in chunk:
        poly_texts = poly_text(p)
        lines.append(
            f'        p({p["id"]}, "{p["name"]}", "{p["owner"]}", "{p["terrain"]}", {p["vp"]}, '
            f'{", ".join(poly_texts)}),'
        )
    lines.append("    )")
    lines.append("")

lines.append(
    "    val provinces: List<ProvinceData> = " +
    " + ".join(f"provinces{i}()" for i in range(len(province_chunks)))
)
lines.append("")
lines.append("    private fun adjacencyList(): List<Pair<Int, Int>> = listOf(")
adj_list = sorted(adjacency)
for i in range(0, len(adj_list), 8):
    chunk = adj_list[i:i + 8]
    lines.append("        " + ", ".join(f"{a} to {b}" for a, b in chunk) + ",")
lines.append("    )")
lines.append("    val adjacency: List<Pair<Int, Int>> = adjacencyList()")
lines.append("")
lines.append("    private fun seaEdgeList(): List<Pair<Int, Int>> = listOf(")
sea_list = sorted(sea_edges)
for i in range(0, len(sea_list), 8):
    chunk = sea_list[i:i + 8]
    lines.append("        " + ", ".join(f"{a} to {b}" for a, b in chunk) + ",")
lines.append("    )")
lines.append("    val seaEdges: List<Pair<Int, Int>> = seaEdgeList()")
lines.append("}")
open(KOTLIN, "w", encoding="utf-8").write("\n".join(lines) + "\n")

print("provinces:", len(provinces), "adjacency:", len(adjacency), "sea edges:", len(sea_edges),
      "neutral polygons:", len(neutral))
print("coastal:", [p["name"] for p in provinces if coastal[p["id"]]])
print("sea:", [(provinces[a]["name"], provinces[b]["name"]) for a, b in sorted(sea_edges)])
print("point total:", sum(len(pts) for p in provinces for pts in p["polygons"]))
print("capitals:", capitals)
for p in provinces:
    print(f'  {p["id"]:2d} {p["name"]} ({p["owner"]}, {p["terrain"]}, vp{p["vp"]}) parts={len(p["polygons"])} pts={sum(len(x) for x in p["polygons"])}')
