"""Deterministic placeholder content, used only when tools/venuegen/content/*.json is missing."""
import random

_r = random.Random(7)
_A = ["Nova", "Helix", "Quanta", "Lumen", "Vector", "Orbit", "Pulse", "Atlas", "Cinder", "Prism", "Tessel", "Verde"]
_B = ["Labs", "Works", "Systems", "Studio", "Dynamics", "Collective", "Forge", "Foundry", "Interactive", "Motion"]


def exhibitors():
    out = {}
    for zone in ["SPACE", "ROBOTICS", "GAMING", "DIGITAL_ARTS", "MOBILITY", "GREEN", "LAUNCHPAD"]:
        items = []
        for i in range(45):
            name = f"{_A[(i + len(zone)) % len(_A)]} {_B[(i * 7 + len(zone)) % len(_B)]} {i + 1}"
            items.append(dict(name=name, tagline="Placeholder exhibitor", description="Placeholder description.",
                              category="Technology", country=_r.choice(["VN", "JP", "DE", "US", "KR", "FR"]),
                              brandColor="#%06X" % _r.randint(0x202020, 0xD0D0D0), monogram=name[:2].upper(),
                              products=["Product A", "Product B", "Product C"], tags=["tech", zone.lower()],
                              demos=["Live demo", "Hands-on session"], theme="SPACE"))
        out[zone] = items
    return out


def _session(i, kind="TALK"):
    return dict(title=f"Session {i}", kind=kind, description="Placeholder session.", level="All levels",
                language="EN", tags=["tech"], speakers=1, zone="SPACE")


def sessions():
    out = {"CORE": {"keynotes": [_session(i, "KEYNOTE") for i in range(12)], "shows": [_session(i, "SHOW") for i in range(3)]}}
    for zone in ["SPACE", "ROBOTICS", "GAMING", "DIGITAL_ARTS", "MOBILITY", "GREEN"]:
        out[zone] = [_session(i, "SHOW" if i in (8, 16) else "TALK") for i in range(18)]
    out["SUMMIT"] = [_session(i, "PANEL") for i in range(18)]
    out["WORKSHOPS"] = [_session(i, "WORKSHOP") for i in range(36)]
    return out


def speakers():
    return [dict(name=f"Speaker {i}", title="Engineer", company="Placeholder", bio="Placeholder bio.") for i in range(110)]


def meeting_rooms():
    return [dict(name=f"Room {i}", description="Meeting room.", amenities=["Screen", "Whiteboard"]) for i in range(16)]
