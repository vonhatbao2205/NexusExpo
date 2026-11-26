"""Top-down SVG preview of the generated venue (for design review only)."""

COL = dict(SITE="#E9ECF2", FLOOR="#FFFFFF", CORRIDOR="#F7F8FB", PLAZA="#DDE2EC", WATER="#A9CDEB", LAWN="#CFE6C4",
           RING="#C08A3E", TRACK="#4A4E57", BRIDGE="#F3EBD7", ROOF="#00000000", PLANTER="#8DBF83")


def render(venue, path, nav=True):
    zones = {z["id"]: z for z in venue["zones"]}
    for level in venue["levels"]:
        b = level["bounds"]
        w, h = b["right"] - b["left"], b["bottom"] - b["top"]
        s = 3
        out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w * s:.0f}" height="{h * s:.0f}" '
               f'viewBox="{b["left"]} {b["top"]} {w} {h}" style="background:#F5F6FA">']

        def pts(points):
            return " ".join(f'{p["x"]},{p["y"]}' for p in points)

        def poly(points, fill, stroke="none", sw=0.3, op=1.0):
            out.append(f'<polygon points="{pts(points)}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" fill-opacity="{op}"/>')

        for d in venue["decor"]:
            if d["levelId"] != level["id"]:
                continue
            k = d["kind"]
            if k == "TREE":
                p = d["points"][0]
                out.append(f'<circle cx="{p["x"]}" cy="{p["y"]}" r="{d["radius"]}" fill="#7DB36F"/>')
            elif k == "FLOOR" and d.get("zoneId") in zones and level["id"] == 1:
                poly(d["points"], "#1E1B2E" if d["zoneId"] == "GAMING" else "#FFFFFF", zones[d["zoneId"]]["color"], 0.8)
            elif k == "TRACK":
                out.append(f'<polygon points="{pts(d["points"])}" fill="none" stroke="#3A3F49" stroke-width="4"/>')
            elif k in ("SCREEN", "ROOF") and len(d["points"]) == 2:
                out.append(f'<polyline points="{pts(d["points"])}" fill="none" stroke="#9AA3B5" stroke-width="0.5"/>')
            else:
                poly(d["points"], COL.get(k, "#ddd"), op=0.55 if k == "RING" else 1)
        for o in venue["objects"]:
            if o["levelId"] != level["id"]:
                continue
            z = zones[o["zoneId"]]
            fill = z["color"] if o["kind"] != "SERVICE" else "#2B3242"
            op = {"OPEN": 0.85, "LIMITED": 0.7, "FULL": 0.55, "CLOSED": 0.35}[o.get("availability", "OPEN")]
            poly(o["footprint"], fill, "#ffffff", 0.35, op)
            c = o["entrance"]
            out.append(f'<text x="{c["x"]}" y="{c["y"]}" font-size="2.2" text-anchor="middle" fill="#0D1220" '
                       f'font-family="sans-serif">{o["code"]}</text>')
        if nav:
            nodes = {n["id"]: n for n in venue["nav"]["nodes"]}
            for e in venue["nav"]["edges"]:
                a, bb = nodes[e["a"]], nodes[e["b"]]
                if a["levelId"] == level["id"] and bb["levelId"] == level["id"]:
                    out.append(f'<line x1="{a["x"]}" y1="{a["y"]}" x2="{bb["x"]}" y2="{bb["y"]}" stroke="#ff3355" '
                               f'stroke-width="0.25" stroke-opacity="0.7"/>')
        out.append("</svg>")
        p = path.replace(".svg", f"_L{level['id']}.svg")
        with open(p, "w") as f:
            f.write("\n".join(out))
