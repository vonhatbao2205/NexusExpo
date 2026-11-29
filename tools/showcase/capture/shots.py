"""Shot list for the showcase video. Run: python3 shots.py <take> [<take> ...]

Each take is recorded from the emulator with grab.py and saved with a touch
sidecar for the overlays. Coordinates are in display pixels (1080x2400 portrait).
"""
import os
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import ui  # noqa: E402
from director import Take  # noqa: E402
from gestures import Timeline  # noqa: E402

OUT = os.environ.get("TAKES_DIR", os.path.join(HERE, "takes"))
os.makedirs(OUT, exist_ok=True)


def back(n=1, wait=0.6):
    for _ in range(n):
        ui.sh("input keyevent KEYCODE_BACK")
        time.sleep(wait)


def to_explore():
    ui.sh("am start -n com.nexus.expo/.MainActivity")
    time.sleep(1.2)
    n = ui.dump()
    e = ui.find(n, text="Explore")
    if e:
        ui.tap_node(e)
        time.sleep(1.0)


def reset_view():
    n = ui.dump()
    r = ui.find(n, desc="Reset view")
    if r:
        ui.tap_node(r)
        time.sleep(1.6)


def deselect():
    n = ui.dump()
    d = ui.find(n, desc="Deselect") or ui.find(n, desc="Close")
    if d:
        ui.tap_node(d)
        time.sleep(0.8)


def tl():
    return Timeline()


# ---------------------------------------------------------------- takes
def t_pan():
    to_explore(); deselect(); reset_view()
    # zoom in a little before recording so panning has somewhere to go
    with Take("pre", OUT) as t:
        t.touches(tl().pinch(540, 1000, 160, 330, 700))
    time.sleep(1.0)
    with Take("pan", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.drag([(760, 1250), (520, 1080), (330, 860)], 1100).wait(450)
        g.drag([(300, 760), (520, 980), (820, 1320)], 1300).wait(450)
        g.drag([(780, 1300), (620, 1120), (560, 900)], 900).wait(600)
        # clamp: keep shoving the map out to the right, it stops at the bound
        g.drag([(160, 1000), (560, 1010), (1000, 1020)], 650, label="clamp").wait(160)
        g.drag([(160, 1000), (560, 1000), (1000, 1000)], 650, label="clamp").wait(160)
        g.drag([(160, 1000), (560, 1000), (1000, 1000)], 650, label="clamp").wait(500)
        g.drag([(900, 1100), (600, 1060), (420, 1000)], 1000).wait(400)
        t.touches(g).sleep(0.8)




def play(g):
    """Run a gesture timeline without recording (setup moves)."""
    import tempfile
    p = os.path.join(tempfile.gettempdir(), "tl_setup.txt")
    g.save(p, p + ".json")
    ui.adb("push", p, "/data/local/tmp/tl_setup.txt")
    ui.sh("/data/local/tmp/touchplay /dev/input/event2 /data/local/tmp/tl_setup.txt")


def clean_map(settle=1.2):
    """Fresh process for every take: default camera, no selection, filter or open sheet, clock back to now.
    The visitor's plan, favourites and account live in Room/Supabase and survive."""
    ui.sh("am force-stop com.nexus.expo")
    time.sleep(0.5)
    ui.sh("am start -n com.nexus.expo/.MainActivity")
    for _ in range(20):
        time.sleep(0.5)
        n = ui.dump()
        if ui.find(n, desc="Reset view"):
            break
    time.sleep(settle)


def zoom_robotics():
    play(tl().pinch(760, 1040, 120, 330, 900, angle=-60))
    time.sleep(1.2)


def t_select():
    clean_map(); zoom_robotics()
    with Take("select", OUT) as t:
        t.sleep(0.8)
        g = tl()
        g.tap(700, 920, label="select R06").wait(1900)
        g.tap(700, 920, label="deselect").wait(1500)
        g.tap(585, 1062, label="select").wait(1500)
        g.tap(575, 1110, label="select other").wait(1500)
        g.tap(420, 1350, label="tap floor").wait(1300)
        t.touches(g).sleep(0.6)


def t_hit():
    clean_map()
    with Take("hit", OUT) as t:
        t.sleep(0.8)
        g = tl()
        g.tap(735, 1052, label="small booth at the default view").wait(1300)
        g.pinch(650, 1050, 110, 330, 1200, angle=-60, label="zoom").wait(450)
        g.drag([(500, 1150), (600, 1200), (680, 1230)], 800, label="pan").wait(900)
        # two neighbouring booths, 30 px apart across their shared wall
        g.tap(410, 1105, label="G08 near its edge").wait(1500)
        g.tap(440, 1105, label="G07 across the seam").wait(1500)
        g.tap(440, 1105, label="deselect").wait(1000)
        t.touches(g).sleep(0.4)


def where(text=None, desc=None, contains=False, nodes=None):
    n = ui.find(nodes or ui.dump(), text=text, desc=desc, contains=contains)
    if not n:
        raise LookupError(text or desc)
    return ui.center(n)


def t_pinch():
    clean_map()
    with Take("pinch", OUT) as t:
        t.sleep(0.7)
        g = tl()
        g.pinch(760, 1050, 100, 300, 1300, angle=-60, label="zoom in around Robotics").wait(700)
        g.pinch(700, 1000, 90, 330, 1300, angle=-50, label="zoom in further").wait(900)
        g.pinch(700, 1000, 100, 300, 1000, angle=-50, label="max zoom").wait(900)
        g.pinch(540, 950, 330, 90, 1200, angle=-60, label="zoom out").wait(500)
        g.pinch(540, 950, 330, 90, 1100, angle=-60, label="zoom out").wait(400)
        g.pinch(540, 950, 300, 90, 900, angle=-60, label="min zoom").wait(800)
        g.double_tap(430, 1080, label="double tap").wait(1400)
        t.touches(g).sleep(0.4)


def t_clock():
    clean_map()
    play(tl().pinch(560, 980, 120, 250, 800, angle=-55))
    time.sleep(1.0)
    with Take("clock", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(487, 220, label="open the expo clock").wait(1400)
        # slider runs 08:00 (x=53) .. 21:00 (x=1027) at y≈1998
        x0 = 53 + (10 * 60 + 40 - 480) / 780 * 974
        g.drag([(x0, 1998), (x0 + 200, 1996), (x0 + 420, 1998)], 2600, label="scrub to the afternoon").wait(900)
        x1 = x0 + 420
        g.drag([(x1, 1998), (x1 + 180, 1999), (53 + (19 * 60 + 30 - 480) / 780 * 974, 1998)], 2000, label="scrub to night").wait(1600)
        t.touches(g).sleep(0.5)


def t_legend():
    clean_map()
    with Take("legend", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(985, 894, label="legend").wait(1500)
        g.drag([(540, 2000), (540, 1500), (540, 1100)], 900, label="scroll legend").wait(1300)
        g.drag([(540, 2050), (540, 1600), (540, 1300)], 800, label="scroll legend").wait(1400)
        g.drag([(540, 1000), (540, 1500), (540, 2200)], 700, label="close legend").wait(1200)
        t.touches(g).sleep(0.2)


def t_search():
    clean_map()
    from gestures import type_keys
    with Take("search", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(165, 220, label="open search").wait(1100)
        type_keys(g, "robot").wait(1500)
        g.tap(992, 2180, label="search key").wait(1600)
        t.touches(g)
    # pick the first result row from the sheet
    n = ui.dump()
    print([x for x, _ in ui.texts(n)][:40])


def t_filters():
    clean_map()
    tap_xy = {}
    # dry run to read the chip positions
    ui.tap(*where(text="Filters", nodes=ui.dump()[::-1]))
    time.sleep(1.4)
    n = ui.dump()
    for k in ("Robotics", "Available", "Done", "Clear filters", "Booths"):
        tap_xy[k] = where(text=k, nodes=n)
    back(1, 1.0)
    clean_map()
    with Take("filters", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(661, 1968, label="Filters").wait(1300)
        g.tap(*tap_xy["Robotics"], label="district Robotics").wait(700)
        g.tap(*tap_xy["Booths"], label="type Booths").wait(700)
        g.tap(*tap_xy["Available"], label="status Available").wait(900)
        g.tap(*tap_xy["Done"], label="done").wait(2200)
        t.touches(g)
    print(tap_xy)
    print([x for x, _ in ui.texts()][:30])



def t_search2():
    """Continues from t_search: fly to a result, then a query with no match."""
    from gestures import type_keys
    with Take("search2", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(385, 1800, label="result: Copper Heron Works").wait(2600)
        g.tap(882, 224, label="clear query").wait(900)
        g.tap(420, 225, label="focus field").wait(900)
        type_keys(g, "qwz").wait(1700)
        g.tap(992, 2180, label="search key").wait(2200)
        g.tap(882, 224, label="clear").wait(1600)
        t.touches(g).sleep(0.3)


FILTER_XY = {"Robotics": (623.0, 1174.5), "Available": (163.5, 1920.5), "Done": (790.5, 2215.5), "Booths": (145.0, 1605.5)}


def apply_filter():
    g = tl()
    g.tap(661, 1968).wait(1300)
    for k in ("Robotics", "Booths", "Available"):
        g.tap(*FILTER_XY[k]).wait(500)
    g.tap(*FILTER_XY["Done"]).wait(1200)
    play(g)


def t_sheet():
    clean_map(); zoom_robotics()
    with Take("sheet", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(700, 920, label="select R07").wait(1800)
        g.drag([(540, 1585), (540, 1100), (540, 640)], 750, label="expand sheet").wait(1600)
        g.drag([(540, 1900), (540, 1500), (540, 1050)], 800, label="scroll details").wait(1300)
        g.drag([(540, 1050), (540, 1500), (540, 1950)], 800, label="scroll back").wait(900)
        g.drag([(540, 700), (540, 1200), (540, 1650)], 700, label="collapse sheet").wait(1500)
        t.touches(g).sleep(0.3)


def t_plan():
    clean_map(); zoom_robotics()
    with Take("plan", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.long_press(600, 1068, hold=700, label="long-press adds R17 to the plan").wait(2200)
        t.touches(g).sleep(0.2)
    print([x for x, _ in ui.texts()][:40])
    ui.shot(os.path.join(OUT, "plan_end.png"))


def t_reset():
    clean_map(); apply_filter(); zoom_robotics()
    play(tl().tap(700, 920))
    time.sleep(1.5)
    with Take("reset", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.drag([(400, 1100), (500, 1000), (620, 900)], 800, label="pan").wait(700)
        g.tap(985, 1450, label="reset view").wait(2600)
        t.touches(g).sleep(0.3)


def t_rotate():
    import phys
    clean_map(); apply_filter(); zoom_robotics()
    play(tl().tap(700, 920))
    time.sleep(1.5)
    with Take("rotate", OUT) as t:
        t.sleep(1.0)
        t.mark("rotate to landscape")
        phys.animate_rotation([0, 0, 0], [0, 0, -90], 0.55)
        t.sleep(4.0)
        t.mark("rotate back to portrait")
        phys.animate_rotation([0, 0, -90], [0, 0, 0], 0.55)
        t.sleep(3.5)



def t_plan2():
    """R17 is in the plan (from t_plan). Remove it from the sheet, then locate a stop on the other floor."""
    clean_map(); zoom_robotics()
    with Take("plan2", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.drag([(500, 1350), (500, 1000), (500, 650)], 900, label="pan the plan pins up").wait(700)
        g.tap(175, 1869, label="My plan").wait(1700)
        g.drag([(540, 2100), (540, 1500), (540, 900)], 900, label="scroll the list").wait(1100)
        g.tap(985, 1998, label="remove R17 from the plan").wait(2300)
        g.tap(450, 1398, label="locate a stop on L2").wait(3200)
        t.touches(g).sleep(0.3)



def t_views():
    """2D plan <-> 2.5D model, then the upper floor and a meeting room."""
    clean_map()
    with Take("views", OUT) as t:
        t.sleep(0.6)
        g = tl()
        g.tap(985, 636, label="2D plan").wait(2000)
        g.pinch(540, 900, 120, 260, 1000, angle=-55, label="zoom the plan").wait(900)
        g.tap(985, 636, label="back to 2.5D").wait(2200)
        g.tap(985, 1450, label="reset").wait(1500)
        g.tap(985, 379, label="L2 Summit Level").wait(2600)
        g.pinch(540, 950, 110, 250, 1000, angle=-55, label="zoom L2").wait(1200)
        t.touches(g).sleep(0.3)
    ui.shot(os.path.join(OUT, "views_end.png"))



def t_room():
    """Continues from t_views (L2, zoomed): a meeting room and its booking slots."""
    with Take("room", OUT) as t:
        t.sleep(0.5)
        g = tl()
        g.tap(500, 1090, label="Raincomb Room").wait(1800)
        g.drag([(540, 1585), (540, 1100), (540, 640)], 750, label="expand").wait(1700)
        g.drag([(540, 1900), (540, 1500), (540, 1000)], 900, label="scroll to the slots").wait(1800)
        t.touches(g).sleep(0.3)
    ui.shot(os.path.join(OUT, "room_end.png"))



def lock_portrait(on=True):
    ui.sh(f"settings put system accelerometer_rotation {0 if on else 1}")
    if on:
        ui.sh("settings put system user_rotation 0")


def t_badge():
    import phys
    clean_map()
    lock_portrait(True)
    ui.tap(*where(text="You"))
    time.sleep(1.6)
    try:
        with Take("badge", OUT) as t:
            t.sleep(0.8)
            t.touches(tl().tap(540, 400, label="open the entry badge").wait(1800))
            t.mark("tilt")
            phys.wobble(7.5)
            t.sleep(0.8)
            t.touches(tl().tap(95, 214, label="back").wait(1500))
    finally:
        phys.set_rotation(0, 0, 0)
        lock_portrait(False)


def t_agenda():
    clean_map()
    with Take("agenda", OUT) as t:
        t.sleep(0.5)
        g = tl()
        g.tap(420, 2263, label="Agenda tab").wait(1600)
        g.drag([(540, 2000), (540, 1500), (540, 950)], 900, label="scroll the timeline").wait(800)
        g.drag([(540, 2000), (540, 1400), (540, 800)], 900, label="scroll").wait(900)
        g.tap(540, 1250, label="open a session").wait(2400)
        g.drag([(540, 2000), (540, 1500), (540, 900)], 900, label="scroll the session").wait(1500)
        t.touches(g).sleep(0.3)
    ui.shot(os.path.join(OUT, "agenda_end.png"))


def t_exhibitors():
    from gestures import type_keys
    clean_map()
    with Take("exhibitors", OUT) as t:
        t.sleep(0.5)
        g = tl()
        g.tap(658, 2263, label="Exhibitors tab").wait(1600)
        g.drag([(900, 650), (600, 640), (250, 650)], 800, label="district cards").wait(900)
        g.drag([(250, 650), (600, 660), (950, 650)], 700, label="back").wait(800)
        # A-Z rail on the right edge: scrub from A down the alphabet
        g.drag([(1035, 1134), (1035, 1560), (1035, 2000)], 2200, label="A-Z rail").wait(1200)
        g.tap(540, 456, label="search").wait(900)
        type_keys(g, "solar").wait(1800)
        t.touches(g).sleep(0.3)
    ui.shot(os.path.join(OUT, "exhibitors_end.png"))



def t_night():
    """Settings -> Dark theme, then the map's night plan with the glowing route."""
    clean_map()
    ui.tap(*where(text="You"))
    time.sleep(1.5)
    with Take("night", OUT) as t:
        t.sleep(0.5)
        g = tl()
        g.tap(975, 248, label="settings").wait(1500)
        g.tap(831, 489, label="Dark theme").wait(1800)
        g.tap(105, 219, label="back").wait(1100)
        g.tap(182, 2263, label="Explore").wait(2200)
        g.pinch(600, 950, 110, 260, 1100, angle=-55, label="zoom the night map").wait(900)
        g.drag([(700, 1200), (600, 1050), (450, 900)], 1000, label="pan").wait(1600)
        t.touches(g).sleep(0.3)



def t_immersive():
    """The Filament model: orbit, zoom, separate the levels, day/night lighting."""
    clean_map()
    with Take("immersive", OUT) as t:
        t.sleep(0.5)
        g = tl()
        g.tap(985, 765, label="open 3D").wait(3800)
        g.pinch(540, 1300, 230, 190, 900, angle=-60, label="zoom out a little").wait(500)
        g.drag([(760, 1500), (560, 1490), (380, 1480)], 1800, label="orbit").wait(500)
        g.drag([(540, 1300), (540, 1360), (540, 1420)], 900, label="tilt").wait(500)
        g.tap(380, 2230, label="separate the two levels").wait(2800)
        g.drag([(380, 1500), (560, 1510), (760, 1520)], 1800, label="orbit back").wait(700)
        g.tap(856, 2230, label="night lighting off").wait(2000)
        g.tap(856, 2230, label="night lighting on").wait(1800)
        t.touches(g).sleep(0.3)



def set_theme(name):
    clean_map()
    ui.tap(*where(text="You")); time.sleep(1.4)
    ui.tap(975, 248); time.sleep(1.4)
    ui.tap(*where(text=name)); time.sleep(1.4)
    back(1, 1.0)


def t_launch():
    """Cold start: splash with the Nexus N, then the map comes in."""
    ui.sh("am force-stop com.nexus.expo")
    ui.sh("input keyevent KEYCODE_HOME")
    time.sleep(1.5)
    with Take("launch", OUT) as t:
        t.sleep(0.6)
        t.shell("am start -n com.nexus.expo/.MainActivity", label="launch")
        t.sleep(5.5)


def t_vietnamese():
    """The same screens with the per-app language set to Vietnamese."""
    ui.sh("cmd locale set-app-locales com.nexus.expo --locales vi-VN")
    try:
        clean_map()
        with Take("vietnamese", OUT) as t:
            t.sleep(0.8)
            g = tl()
            g.tap(165, 220, label="Tìm kiếm").wait(1500)
            g.tap(985, 224, label="collapse").wait(900)
            g.tap(420, 2263, label="Lịch").wait(2000)
            g.tap(658, 2263, label="Nhà triển lãm").wait(2000)
            g.tap(898, 2263, label="Bạn").wait(2000)
            t.touches(g).sleep(0.3)
    finally:
        ui.sh("cmd locale set-app-locales com.nexus.expo --locales en-US")



def t_landscape():
    """Other screens laid out for landscape: navigation rail, agenda, directory, badge."""
    import phys
    clean_map()
    phys.animate_rotation([0, 0, 0], [0, 0, -90], 0.5)
    time.sleep(3.0)
    try:
        with Take("landscape", OUT) as t:
            t.sleep(0.8)
            g = Timeline(width=2400, height=1080, rotation=1)
            g.tap(111, 497, label="Agenda").wait(2200)
            g.tap(111, 683, label="Exhibitors").wait(2200)
            g.drag([(1500, 300), (1100, 300), (700, 300)], 900, label="district cards").wait(1400)
            g.tap(111, 870, label="You").wait(2200)
            t.touches(g).sleep(0.3)
    finally:
        phys.animate_rotation([0, 0, -90], [0, 0, 0], 0.5)
        time.sleep(2.0)



def t_onboarding():
    """First launch: the three onboarding pages and the sign-in screen. Wipes local app data;
    the account is restored by signing in again off camera."""
    ui.sh("am force-stop com.nexus.expo")
    ui.sh("pm clear com.nexus.expo")
    ui.sh("cmd locale set-app-locales com.nexus.expo --locales en-US")
    ui.sh("input keyevent KEYCODE_HOME")
    time.sleep(1.5)
    with Take("onboarding", OUT) as t:
        t.sleep(0.5)
        t.shell("am start -n com.nexus.expo/.MainActivity", label="first launch")
        t.sleep(4.2)
        g = tl()
        g.drag([(900, 1300), (600, 1310), (180, 1320)], 650, label="next page").wait(2600)
        g.drag([(900, 1300), (600, 1310), (180, 1320)], 650, label="next page").wait(2800)
        t.touches(g)
    print([x for x, _ in ui.texts()])



# ---------------------------------------------------------------- main (keep last)
if __name__ == "__main__":
    TAKES = {k[2:]: v for k, v in globals().items() if k.startswith("t_")}
    for name in sys.argv[1:]:
        TAKES[name]()
