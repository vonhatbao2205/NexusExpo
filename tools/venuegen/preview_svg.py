"""Top-down SVG preview of the generated venue (for design review only)."""

COL = dict(SITE="#ECE7DC", FLOOR="#F7F5EF", CORRIDOR="#DCD5C6", PLAZA="#E4DDCE", WATER="#9CC7E6", LAWN="#B9D8A6",
           RING="#C08A3E", TRACK="#4A4E57", BRIDGE="#E9E2D2", ROOF="#00000000")


def render(venue, path):
    zones = {z["id"]: z for z in venue["zones"]}
    for level in venue["levels"]:
        b = level["bounds"]
        w, h = b["right"] - b["left"], b["bottom"] - b["top"]
        s = 3
        out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w * s:.0f}" height="{h * s:.0f}" '
               f'viewBox="{b["left"]} {b["top"]} {w} {h}" style="background:#F4F1EA">']

        def poly(pts, fill, stroke="none", sw=0.3, op=1.0):
            d = " ".join(f'{p["x"]},{p["y"]}' for p in pts)
            out.append(f'<polygon points="{d}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" fill-opacity="{op}"/>')

        for d in venue["decor"]:
            if d["levelId"] != level["id"]:
                continue
            k = d["kind"]
            if k == "TREE":
                p = d["points"][0]
                out.append(f'<circle cx="{p["x"]}" cy="{p["y"]}" r="{d["radius"]}" fill="#5E9B5A"/>')
            elif k == "FLOOR" and d.get("zoneId") in zones and level["id"] == 1:
                poly(d["points"], "#1E1B2E" if d["zoneId"] == "GAMING" else "#FBFAF6", zones[d["zoneId"]]["color"], 0.8)
            elif k == "TRACK":
                d2 = " ".join(f'{p["x"]},{p["y"]}' for p in d["points"])
                out.append(f'<polygon points="{d2}" fill="none" stroke="#3A3F49" stroke-width="5"/>')
            elif k in ("SCREEN", "ROOF"):
                d2 = " ".join(f'{p["x"]},{p["y"]}' for p in d["points"])
                out.append(f'<polyline points="{d2}" fill="none" stroke="#999" stroke-width="0.6"/>')
            else:
                poly(d["points"], COL.get(k, "#ddd"), op=0.9 if k == "RING" else 1)
        for o in venue["objects"]:
            if o["levelId"] != level["id"]:
                continue
            z = zones[o["zoneId"]]
            fill = z["color"] if o["kind"] != "SERVICE" else "#2B2F38"
            op = {"OPEN": 0.85, "LIMITED": 0.65, "FULL": 0.45, "CLOSED": 0.2}[o.get("availability", "OPEN")]
            poly(o["footprint"], fill, "#ffffff", 0.35, op)
            c = o["entrance"]
            out.append(f'<text x="{c["x"]}" y="{c["y"]}" font-size="2" text-anchor="middle" fill="#111">{o["code"]}</text>')
        nodes = {n["id"]: n for n in venue["nav"]["nodes"]}
        for e in venue["nav"]["edges"]:
            a, bb = nodes[e["a"]], nodes[e["b"]]
            if a["levelId"] == level["id"] and bb["levelId"] == level["id"]:
                out.append(f'<line x1="{a["x"]}" y1="{a["y"]}" x2="{bb["x"]}" y2="{bb["y"]}" stroke="#ff3355" stroke-width="0.25" stroke-opacity="0.6"/>')
        out.append("</svg>")
        p = path.replace(".svg", f"_L{level['id']}.svg")
        with open(p, "w") as f:
            f.write("\n".join(out))
