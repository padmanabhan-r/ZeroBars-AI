"""Builds the seeded demo trip pack for Mount Seymour Trail from real data, so steps 6 to 9 work before Plan trip.

Inputs (fetched 26 Nov 2026): design/comp/data/osm.json (OpenStreetMap via Overpass), design/comp/data/dem.json
(Open-Meteo elevation grid) and the Open-Meteo forecast for 28 Nov 2026 below. Hazards, gear and the brief are
written here from those facts; in Plan trip (step 10) the cloud model writes them and code checks every place.
Run: python3 tools/demo-pack/make_pack.py
"""
import heapq, json, math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
osm = json.loads((ROOT / "design/comp/data/osm.json").read_text())
dem = json.loads((ROOT / "design/comp/data/dem.json").read_text())
OUT = ROOT / "app/src/main/assets/packs/mount-seymour"


def hav(a, b):
    r = 6_371_000
    p1, p2 = math.radians(a[0]), math.radians(b[0])
    dp, dl = p2 - p1, math.radians(b[1] - a[1])
    return 2 * r * math.asin(math.sqrt(math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2))


def key(p):
    return (round(p[0], 5), round(p[1], 5))


graph = {}
for w in osm["ways"]:
    if not w["name"] or not w["name"].startswith("Mount Seymour Trail"):
        continue
    pen = 1.6 if "Winter" in w["name"] else 1.0
    for a, b in zip(w["pts"], w["pts"][1:]):
        d = hav(a, b) * pen
        graph.setdefault(key(a), []).append((key(b), d))
        graph.setdefault(key(b), []).append((key(a), d))

start = min(graph, key=lambda k: hav(k, (49.36844, -122.94914)))
goal = min(graph, key=lambda k: hav(k, (49.39321, -122.94449)))
dist, prev, pq = {start: 0.0}, {}, [(0.0, start)]
while pq:
    d, u = heapq.heappop(pq)
    if u == goal:
        break
    if d > dist[u]:
        continue
    for v, w in graph[u]:
        if d + w < dist.get(v, 1e18):
            dist[v], prev[v] = d + w, u
            heapq.heappush(pq, (d + w, v))
route = [goal]
while route[-1] != start:
    route.append(prev[route[-1]])
route.reverse()
one_way = sum(hav(a, b) for a, b in zip(route, route[1:]))

# Elevation along the route from the grid (bilinear), smoothed over ~150 m to keep grid noise out of the gain.
lat0, lat1, lon0, lon1 = dem["bbox"]
n = dem["n"]
E = [dem["elev"][i * n:(i + 1) * n] for i in range(n)]


def elev(lat, lon):
    fi = (lat - lat0) / (lat1 - lat0) * (n - 1)
    fj = (lon - lon0) / (lon1 - lon0) * (n - 1)
    i, j = int(fi), int(fj)
    ti, tj = fi - i, fj - j
    i2, j2 = min(i + 1, n - 1), min(j + 1, n - 1)
    return (E[i][j] * (1 - ti) * (1 - tj) + E[i2][j] * ti * (1 - tj) + E[i][j2] * (1 - ti) * tj + E[i2][j2] * ti * tj)


samples, acc, last = [], 0.0, route[0]
samples.append(elev(*route[0]))
for p in route[1:]:
    acc += hav(last, p); last = p
    if acc >= 150:
        samples.append(elev(*p)); acc = 0.0
samples.append(elev(*route[-1]))
gain_up = sum(max(0.0, b - a) for a, b in zip(samples, samples[1:]))
gain_down = sum(max(0.0, a - b) for a, b in zip(samples, samples[1:]))
round_trip_gain = gain_up + gain_down  # climbing on the way back counts too

peaks = {p["name"]: p for p in osm["peaks"]}


def pt(name, lat, lon, **kw):
    return {"name": name, "lat": round(lat, 5), "lon": round(lon, 5), **kw}


lakes = {w["name"]: w for w in osm["ways"] if w["water"]}


def lake_centre(name):
    pts = lakes[name]["pts"]
    return sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts)


# Standing water near the route; none of it is a sure source (no springs or taps are mapped on the trail).
water = []
for name in ["Sugar Bowl Pond", "Mystery Lake", "DePencier Lake", "Goldie Lake", "Flower Lake"]:
    if name in lakes:
        la, lo = lake_centre(name)
        d = min(hav((la, lo), r) for r in route)
        if d < 700:
            water.append(pt(name, la, lo, reliability="unknown"))

trailhead = (49.36751, -122.94921)
bailouts = [
    pt("Upper car park (trailhead)", *trailhead, note="Mount Seymour Road ends here; the way out."),
    pt("Brockton Point", peaks["Brockton Point"]["lat"], peaks["Brockton Point"]["lon"], note="Last good turnaround before the open, rockier ground."),
    pt("Pump Peak", peaks["Pump Peak"]["lat"], peaks["Pump Peak"]["lon"], note="Turn back here before the traverse if visibility or time is short."),
]

trip_date = "2026-11-28"
pack = {
    "tripId": "mount-seymour",
    "name": "Mount Seymour Trail",
    "region": "Mount Seymour Provincial Park, North Vancouver, BC",
    "countryIso": "CA",
    "timeZone": "America/Vancouver",
    # The offset the forecast service reported at planning time (BC stays on UTC-7 from 1 Nov 2026). Used before
    # the phone's own zone data, which may predate the change.
    "utcOffsetMinutes": -420,
    "date": trip_date,
    "distanceKm": round(one_way * 2 / 1000, 1),
    "elevationGainM": int(round(round_trip_gain / 10) * 10),
    "estHours": 4,
    "trailhead": {"lat": trailhead[0], "lon": trailhead[1], "elevationM": 1025},
    "summit": {"name": "Mount Seymour", "lat": peaks["Mount Seymour"]["lat"], "lon": peaks["Mount Seymour"]["lon"], "elevationM": 1449},
    "weatherSummary": "Forecast saved 26 Nov for 28 Nov: low cloud in the morning clearing by midday, -2 to 2 °C at 1,265 m, freezing level about 1,150 to 1,240 m, light wind, almost no rain or snow.",
    "weatherSavedAt": "2026-11-26T23:00:00+05:30",
    "hazards": [
        {"type": "exposure", "note": "Narrow traverse above steep drops between Tim Jones Peak and the summit."},
        {"type": "navigation", "note": "In fog the rocky ground past Brockton Point is hard to follow; rough routes branch off toward bluffs."},
        {"type": "weather", "note": "Short November day. Freezing level near the trail: ice on rock is likely in shade."},
        {"type": "water", "note": "No sure water on the trail; ponds and tarns are standing water. Carry enough from the car park."},
        {"type": "wildlife", "note": "Black bears live in the park. Keep food packed and make noise in thick cover."},
    ],
    "waterSources": water,
    "bailoutPoints": bailouts,
    "emergency": {"localNumber": "911", "nearestRangerOrHospital": "Lions Gate Hospital, North Vancouver"},
    "gearChecklist": ["Headlamp", "Warm layer and shell", "Microspikes", "1.5 L water", "Map on this phone", "Charged phone and battery pack"],
}

pack["compactBrief"] = (
    f"Mount Seymour Trail, Mount Seymour Provincial Park, North Vancouver BC. Out and back from the upper car park "
    f"(1,025 m) to Mount Seymour summit (1,449 m): {pack['distanceKm']} km return, about {pack['elevationGainM']} m of "
    f"climbing, about 4 h. In order: Brockton Point (1,265 m, 1.8 km), Pump Peak (1,407 m), Tim Jones Peak (1,425 m), "
    f"summit. Hazards: narrow traverse above steep drops from Tim Jones Peak to the summit; fog makes the rocky ground "
    f"past Brockton Point hard to follow; ice likely, freezing level near 1,200 m; black bears. Water: none sure on "
    f"the trail; Sugar Bowl Pond and small tarns are standing water, treat it. Bail-out: back the way you came to the "
    f"car park; turn back at Brockton Point or Pump Peak if late or in fog. Emergency 911; nearest hospital Lions "
    f"Gate Hospital, North Vancouver."
)
assert len(pack["compactBrief"]) <= 1200, len(pack["compactBrief"])

OUT.mkdir(parents=True, exist_ok=True)
(OUT / "pack.json").write_text(json.dumps(pack, indent=1, ensure_ascii=False))
trail = {"type": "FeatureCollection", "features": [{
    "type": "Feature", "properties": {"name": "Mount Seymour Trail", "role": "route"},
    "geometry": {"type": "LineString", "coordinates": [[round(lo, 6), round(la, 6)] for la, lo in route]},
}]}
# Hazard stretch: from Tim Jones Peak to the summit.
tj = (peaks["Tim Jones Peak"]["lat"], peaks["Tim Jones Peak"]["lon"])
tj_i = min(range(len(route)), key=lambda i: hav(route[i], tj))
trail["features"].append({
    "type": "Feature", "properties": {"name": "Narrow traverse", "role": "hazard"},
    "geometry": {"type": "LineString", "coordinates": [[round(lo, 6), round(la, 6)] for la, lo in route[tj_i:]]},
})
(OUT / "trail.geojson").write_text(json.dumps(trail))
pois = {"type": "FeatureCollection", "features": []}
for name in ["Mount Seymour", "Tim Jones Peak", "Pump Peak", "Brockton Point", "Mystery Peak", "Dinkey Peak", "Runner Peak", "Dog Mountain"]:
    p = peaks.get(name)
    if p:
        pois["features"].append({"type": "Feature", "properties": {"name": name, "kind": "peak", "ele": p.get("ele")},
                                 "geometry": {"type": "Point", "coordinates": [p["lon"], p["lat"]]}})
for w in water:
    pois["features"].append({"type": "Feature", "properties": {"name": w["name"], "kind": "water"},
                             "geometry": {"type": "Point", "coordinates": [w["lon"], w["lat"]]}})
pois["features"].append({"type": "Feature", "properties": {"name": "Upper car park", "kind": "trailhead"},
                         "geometry": {"type": "Point", "coordinates": [trailhead[1], trailhead[0]]}})
(OUT / "pois.geojson").write_text(json.dumps(pois))
print(json.dumps({k: pack[k] for k in ("distanceKm", "elevationGainM")}), "one-way", round(one_way), "up", round(gain_up), "down", round(gain_down),
      "water", [w["name"] for w in water], "brief", len(pack["compactBrief"]))
