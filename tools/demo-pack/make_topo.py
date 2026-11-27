"""Writes topo.json for the demo pack: contour lines (20 m, index every 100 m) from the elevation grid, lakes and the
other named trails from OpenStreetMap, all in lat/lon. The app draws its offline map from this; no tiles needed.
Run after make_pack.py: python3 tools/demo-pack/make_topo.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
osm = json.loads((Path(__file__).parent / "data/osm.json").read_text())
dem = json.loads((Path(__file__).parent / "data/dem.json").read_text())
OUT = ROOT / "app/src/main/assets/packs/mount-seymour/topo.json"

lat0, lat1, lon0, lon1 = dem["bbox"]
n = dem["n"]
E = [dem["elev"][i * n:(i + 1) * n] for i in range(n)]


def ll(i, j):
    return [round(lat0 + (lat1 - lat0) * i / (n - 1), 5), round(lon0 + (lon1 - lon0) * j / (n - 1), 5)]


def contour(level):
    segs = []
    for i in range(n - 1):
        for j in range(n - 1):
            c = [(i, j), (i, j + 1), (i + 1, j + 1), (i + 1, j)]
            v = [E[a][b] for a, b in c]
            pts = []
            for k in range(4):
                a, b = k, (k + 1) % 4
                if (v[a] < level) != (v[b] < level):
                    t = (level - v[a]) / (v[b] - v[a])
                    pts.append((c[a][0] + (c[b][0] - c[a][0]) * t, c[a][1] + (c[b][1] - c[a][1]) * t))
            if len(pts) == 2:
                segs.append(pts)
            elif len(pts) == 4:
                segs += [pts[:2], pts[2:]]
    k = lambda p: (round(p[0], 6), round(p[1], 6))
    ends = {}
    for s in segs:
        ends.setdefault(k(s[0]), []).append(s); ends.setdefault(k(s[1]), []).append(s)
    used, lines = set(), []
    for s in segs:
        if id(s) in used:
            continue
        used.add(id(s)); line = [s[0], s[1]]
        for fwd in (True, False):
            while True:
                tip = line[-1] if fwd else line[0]
                nxt = next((t for t in ends.get(k(tip), []) if id(t) not in used), None)
                if not nxt:
                    break
                used.add(id(nxt)); other = nxt[1] if k(nxt[0]) == k(tip) else nxt[0]
                line.append(other) if fwd else line.insert(0, other)
        lines.append(line)
    return lines


def chaikin(line, rounds=2):
    for _ in range(rounds):
        if len(line) < 3:
            return line
        out = [line[0]]
        for a, b in zip(line, line[1:]):
            out += [(0.75 * a[0] + 0.25 * b[0], 0.75 * a[1] + 0.25 * b[1]), (0.25 * a[0] + 0.75 * b[0], 0.25 * a[1] + 0.75 * b[1])]
        out.append(line[-1]); line = out
    return line


lo, hi = min(min(r) for r in E), max(max(r) for r in E)
contours = []
for level in range(int(lo // 20 + 1) * 20, int(hi) + 1, 20):
    for line in contour(level):
        if len(line) >= 4:
            contours.append({"ele": level, "index": level % 100 == 0, "line": [ll(i, j) for i, j in chaikin(line)]})

water = [{"name": w["name"], "ring": [[round(a, 5), round(b, 5)] for a, b in w["pts"]]} for w in osm["ways"] if w["water"]]
trails = [{"name": w["name"], "rough": (w["sac"] or "").startswith("demanding"),
           "line": [[round(a, 5), round(b, 5)] for a, b in w["pts"]]}
          for w in osm["ways"] if not w["water"] and w["name"]]
topo = {"bbox": [lat0, lat1, lon0, lon1], "contourInterval": 20, "contours": contours, "water": water, "trails": trails,
        "attribution": "© OpenStreetMap contributors; elevation: Open-Meteo"}
OUT.write_text(json.dumps(topo, separators=(",", ":")))
print("contours", len(contours), "water", len(water), "trails", len(trails), "bytes", OUT.stat().st_size)
