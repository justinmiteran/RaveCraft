"""The media player, the linked speakers (two series of tops and subs), their grille and the stands: block textures, icons and, with
`python tools/textures/linked_speakers.py`, the block models and their Blockbench sources. All original; the user picked
each shape from rounds of rendered proposals. Texel density is 16 per block, one pixel per model unit."""
from __future__ import annotations

import math
import random

from block_model import Face, Model, flat, img, pack, padded, put, write_model, write_source

RUBBER = [(26, 27, 32), (38, 40, 47), (52, 55, 64), (72, 76, 88)]
COPPER, COPPER_L = (214, 132, 72), (240, 172, 112)
STEEL = [(58, 61, 68), (78, 82, 90), (101, 106, 115), (128, 133, 142), (158, 163, 171)]
CONE = [(18, 19, 22), (29, 31, 36), (42, 45, 52), (58, 62, 71), (78, 83, 94)]
COPPER_CONE = [(92, 47, 26), (122, 64, 36), (150, 82, 47), (178, 103, 62), (205, 130, 85)]
SHELL = [(30, 32, 37), (40, 43, 49), (53, 56, 64), (66, 70, 79), (84, 89, 100)]
ICON_RUBBER = [(20, 22, 27), (30, 33, 40), (38, 40, 47), (58, 63, 74), (76, 82, 96)]
DARK = (17, 18, 22, 255)
HOLE = (14, 15, 18)
SCREEN, SCREEN_EDGE = (13, 18, 22), (8, 10, 13)
GLOW, GLOW_L = (30, 128, 150), (60, 200, 220)
KEY = (78, 83, 95)
CABLE_END = [(11, 11, 1), (12, 12, 1)]
# The tones of vanilla's copper block, darkest first: the plug's tip is plain copper.
VANILLA_COPPER = [(144, 73, 49), (154, 80, 56), (167, 90, 64), (178, 98, 71), (194, 107, 76), (200, 116, 86),
                  (214, 123, 91), (227, 130, 108)]
# The network tester's palette: a dot above each rear socket tells left (orange) from right (blue); seen from
# behind, the left output is on the right.
BLUE = (90, 169, 240)
ORANGE = (240, 160, 48)
PIN_HOLE = (24, 22, 24)
CABLE_COPPER = [(110, 56, 36), (150, 84, 56), (184, 112, 78), (212, 146, 108), (232, 178, 142)]
LED_LIT, LED_DARK = (90, 230, 120), (38, 62, 46)
# The same equaliser as the other speakers
EQ_LOGO = ["....#..", "..#.#..", "..#.#.#", "#.#.#.#"]
GRILLE_K = 1.05   # brightness of the tinted grille layer
GRILLE_Z, LOGO_Z = .05, .1  # thickness of the logo, and how far it stands out of the grille


def rubber(w, h, seed=5):
    r = random.Random(seed)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, RUBBER[1] if r.random() > 0.18 else RUBBER[2])
    for x in range(w):
        put(i, x, 0, RUBBER[2])
    for y in range(h):
        put(i, 0, y, RUBBER[2])
        put(i, w - 1, y, RUBBER[0])
    for x in range(w):
        put(i, x, h - 1, RUBBER[0])
    return i


def shell(w, h, seed=9):
    """Moulded grey plastic."""
    r = random.Random(seed)
    i = img(w, h)
    b = [(47, 50, 57), (53, 56, 64), (59, 63, 71)]
    for y in range(h):
        for x in range(w):
            put(i, x, y, b[1] if r.random() < .72 else b[r.choice((0, 2))])
    for x in range(w):
        put(i, x, 0, (72, 76, 86))
        put(i, x, h - 1, (37, 39, 45))
    for y in range(h):
        put(i, 0, y, (66, 70, 79))
        put(i, w - 1, y, (40, 43, 49))
    return i


def steel(w, h, seed=4):
    r = random.Random(seed)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, STEEL[1] if r.random() < .75 else STEEL[r.choice((0, 2))])
    for x in range(w):
        put(i, x, 0, STEEL[3])
    for y in range(h):
        put(i, 0, y, STEEL[2])
        put(i, w - 1, y, STEEL[0])
    for x in range(w):
        put(i, x, h - 1, STEEL[0])
    return i


def grille(w, h, seed=7, k=GRILLE_K):
    """Perforated steel: period-2 holes."""
    r = random.Random(seed)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            hole = x % 2 == 1 and y % 2 == 1
            v = (92 if hole else 168 if (x + y) % 2 == 0 else 150) + r.randint(-8, 8)
            if y == 0 or x == 0:
                v = 205
            if x == w - 1 or y == h - 1:
                v = 112
            v = int(v * k)
            put(i, x, y, (v, v, v + 3))
    return i


def disc(i, cx, cy, rad, cone=CONE, ring=True, cap=None, seed=1):
    """A driver: steel ring, rubber roll, cone lit on its lower right and dust cap."""
    rnd = random.Random(seed)
    for y in range(i.height):
        for x in range(i.width):
            dx, dy = x + .5 - cx, y + .5 - cy
            d = math.hypot(dx, dy)
            if d > rad:
                continue
            lit = -(dx + dy) / (rad * 1.41)  # +1 top left
            if d > rad - 1.1 and ring:
                c = STEEL[2] if lit > .2 else STEEL[1] if lit > -.4 else STEEL[0]
            elif d > rad - 2.3 and ring:
                c = RUBBER[0] if lit > 0 else RUBBER[2]
            elif d > (cap if cap else rad * .3):
                t = 2 - lit * 1.9 * (d / rad) + rnd.choice((0, 0, 0, .6, -.6))
                c = cone[max(0, min(4, round(t)))]
            else:
                c = cone[4] if lit > .05 else cone[3] if lit > -.2 else cone[1]
            put(i, x, y, c)
    return i


def driver(i, cx, cy, rad, capr, seed=1):
    """A driver moulded into the shell: ring, dark roll, even cone and copper dust cap."""
    rnd = random.Random(seed)
    for y in range(i.height):
        for x in range(i.width):
            dx, dy = x + .5 - cx, y + .5 - cy
            d = math.hypot(dx, dy)
            if d > rad:
                continue
            lit = -(dx + dy) / (rad * 1.41)
            if d > rad - 1:
                c = SHELL[4] if lit > .3 else SHELL[3] if lit > -.3 else SHELL[1]
            elif d > rad - 2:
                c = (19, 20, 24)
            elif d > capr:
                t = 2 - lit * 1.6 + rnd.choice((0, 0, 0, 0, .5, -.5))
                c = CONE[max(0, min(4, round(t)))]
            else:
                c = COPPER_CONE[4] if lit > .12 else COPPER_CONE[3] if lit > -.12 else COPPER_CONE[1]
            put(i, x, y, c)


def horn(i, x0, y0, w, h):
    """A square horn: lit rim, sloped walls (dark on top, light below), dark throat."""
    for y in range(h):
        for x in range(w):
            e = min(x, y, w - 1 - x, h - 1 - y)
            if e == 0:
                c = STEEL[3] if (y == 0 or x == 0) else STEEL[0]
            elif abs(x - (w - 1) / 2) < 1.1 and (1 < y < h - 2 or h < 5 and 0 < y < h - 1):
                c = (12, 12, 15)
            elif y == 1:
                c = CONE[0]
            elif y == h - 2:
                c = CONE[4]
            else:
                c = CONE[3] if x > w / 2 else CONE[1]
            put(i, x0 + x, y0 + y, c)


def handle(i, x0, y0, w=5, h=4):
    for y in range(h):
        for x in range(w):
            put(i, x0 + x, y0 + y, HOLE if y else (10, 10, 13))
    for x in range(w):
        put(i, x0 + x, y0 + h - 1, RUBBER[3])
    return i


def socket(i, x0, y0):
    for dx in range(3):
        for dy in range(3):
            put(i, x0 + dx, y0 + dy, STEEL[3] if (dx + dy) % 2 == 0 and (dx, dy) != (1, 1) else HOLE)


def jack(i, x0, y0, side=None, out=None):
    """The socket of a player, an amp or a mixer, bare on the case: the dot above is its side (orange left or A, blue
    right or B, none for a mono one); the line below makes it an output, in the colour of what leaves there."""
    socket(i, x0, y0)
    if side:
        put(i, x0 + 1, y0 - 1, side)
    if out:
        for dx in range(3):
            put(i, x0 + dx, y0 + 3, out)


def back(i, led):
    """Two identical sockets joined by a copper line: either one takes the cable."""
    w, h = i.width, i.height
    x0, y0 = w // 2 - 5, h // 2 - 3
    for y in range(7):
        for x in range(10):
            put(i, x0 + x, y0 + y, STEEL[2] if y == 0 else STEEL[0])
    for x in (1, 6):
        socket(i, x0 + x, y0 + 2)
    put(i, x0 + 4, y0 + 3, COPPER)
    put(i, x0 + 5, y0 + 3, COPPER_L)
    put(i, x0 + 8, y0 + 6, led)
    return i


def eq_color(x, y):
    return COPPER_L if y == 0 or EQ_LOGO[y - 1][x] != "#" else COPPER


def logo(m, cx, top, z):
    """The equaliser in front of a grille whose front is at {@code z}: one thin copper bar per column."""
    for x in range(len(EQ_LOGO[0])):
        lit = [y for y, row in enumerate(EQ_LOGO) if row[x] == "#"]
        if lit:
            bar = img(1, len(lit))
            for k, y in enumerate(lit):
                put(bar, 0, k, eq_color(x, y))
            east = cx + len(EQ_LOGO[0]) / 2 - x
            m.cube([east - 1, top - lit[-1] - 1, z - LOGO_Z], [east, top - lit[0], z - GRILLE_Z], None, only=["north"],
                   north=bar)


def frame(m, x0, x1, y0, y1, z0, z1, mat, b=1):
    m.cube([x0, y0, z0], [x1, y0 + b, z1], mat)
    m.cube([x0, y1 - b, z0], [x1, y1, z1], mat)
    m.cube([x0, y0 + b, z0], [x0 + b, y1 - b, z1], mat)
    m.cube([x1 - b, y0 + b, z0], [x1, y1 - b, z1], mat)


def cap_disc():
    return disc(img(4, 4, (*COPPER_CONE[1], 255)), 2, 2, 4, COPPER_CONE, ring=False, cap=4)


def rubber_top(covered, led=LED_DARK):
    t = Model()
    n = rubber(12, 16)
    p = img(10, 14, DARK)
    horn(p, 0, 0, 10, 4)
    disc(p, 5, 9, 4.8, cap=1.5)
    n.paste(p, (1, 1))
    side = handle(rubber(11, 16, 2), 3, 4)
    t.cube([2, 0, 3], [14, 16, 14], rubber, north=n, east=side, west=side,
           south=Face(back(rubber(12, 16, 3), led), "back"))
    frame(t, 2, 14, 0, 16, 2, 3, rubber)
    if covered:
        t.cube([3, 1, 2.2], [13, 15, 2.9], rubber, north=Face(grille(10, 14, 8), "grille", True))
        logo(t, 8, 13, 2.2)
    return t


def rubber_sub(covered, led=LED_DARK):
    s = Model()
    n = rubber(16, 16)
    p = img(14, 14, DARK)
    disc(p, 7, 7, 7, cap=2.2)
    n.paste(p, (1, 1))
    side = handle(rubber(15, 16, 2), 5, 4)
    s.cube([0, 0, 1], [16, 16, 16], rubber, north=n, east=side, west=side,
           south=Face(back(rubber(16, 16, 3), led), "back"))
    frame(s, 0, 16, 0, 16, 0, 1, rubber)
    if covered:
        s.cube([1, 1, .2], [15, 15, .9], rubber, north=Face(grille(14, 14), "grille", True))
        logo(s, 8, 13, .2)
    else:
        s.cube([6, 6, .4], [10, 10, 1], lambda w, h: cap_disc(), north=cap_disc())
    return s


def molded_top(covered, led=LED_DARK):
    t = Model()
    f = shell(14, 16, 5)
    if covered:
        p = img(12, 8, DARK)
        disc(p, 6, 4, 4, cap=1.2)
        f.paste(p, (1, 7))
    else:
        driver(f, 7, 11, 4.2, 1.2)
    horn(f, 2, 1, 10, 6)
    t.cube([1, 0, 2], [15, 16, 6], shell, north=f)
    side = handle(shell(4, 16, 2), 0, 4, 4)
    t.cube([2, 0, 6], [14, 16, 10], shell, east=side, west=side)
    t.cube([3, 0, 10], [13, 16, 14], shell, south=Face(back(shell(10, 16, 3), led), "back"))
    if covered:
        t.cube([2, 1, 1.25], [14, 9, 2], shell, north=Face(grille(12, 8, 8), "grille", True))
        logo(t, 8, 7, 1.25)
    return t


def molded_sub(covered, led=LED_DARK):
    s = Model()
    side = handle(shell(15, 12, 2), 5, 3)
    n = shell(16, 12, 4)
    if covered:
        p = img(14, 11, DARK)
        disc(p, 7, 5.5, 5.3, cap=1.6)
        n.paste(p, (1, 0))
    else:
        driver(n, 8, 6, 5.8, 1.5)
    s.cube([0, 4, 1], [16, 16, 16], shell, north=n, east=side, west=side,
           south=Face(back(shell(16, 12, 3), led), "back"))
    s.cube([0, 0, 1], [16, 1, 16], shell)
    s.cube([0, 1, 1], [2, 4, 16], shell)
    s.cube([14, 1, 1], [16, 4, 16], shell)
    s.cube([2, 1, 5], [14, 4, 16], flat((13, 14, 17)), south=shell(12, 3, 4))
    s.cube([7.5, 1, 1.5], [8.5, 4, 5], shell)
    if covered:
        s.cube([1, 5, .25], [15, 16, 1], shell, north=Face(grille(14, 11), "grille", True))
        logo(s, 8, 14, .25)
    return s


def screen(i, x0, y0, w, h, lit):
    """A screen showing the level bars when it is lit."""
    for y in range(h):
        for x in range(w):
            put(i, x0 + x, y0 + y, SCREEN_EDGE if y == 0 or x == 0 else SCREEN)
    for x, level in zip(range(1, w - 1, 2), (2, 3, 1, 4, 2)) if lit else ():
        for d in range(min(level, h - 2)):
            put(i, x0 + x, y0 + h - 2 - d, GLOW_L if d == min(level, h - 2) - 1 else GLOW)


# While a track plays, the level bars bounce (proposal A, picked by the user): 8 frames of fixed pseudo-random
# heights, 2 ticks each; the top of each bar is lighter.
BOUNCE = ((2, 3, 1, 3, 2, 1, 3, 2), (3, 1, 2, 2, 3, 3, 1, 2), (1, 2, 3, 1, 2, 3, 2, 3))
FRAMES, FRAMETIME = 8, 2
BAR_TOP = {ORANGE: (255, 214, 120), BLUE: (170, 214, 255), GLOW: GLOW_L}


def bouncing_bars(i, t, x0, bottom, n, top, c, channel=0):
    """n level bars every 2 pixels from x0 at frame t, at most top high; channel B is shifted in time."""
    for k in range(n):
        h = min(top, BOUNCE[k % 3][(t + 3 * channel) % FRAMES])
        for d in range(h):
            put(i, x0 + 2 * k, bottom - d, BAR_TOP[c] if d == h - 1 else c)


def keys(i, x0, y0):
    for dx, top, below in ((0, KEY, RUBBER[3]), (2, COPPER_L, COPPER), (4, KEY, RUBBER[3])):
        put(i, x0 + dx, y0, top)
        put(i, x0 + dx, y0 + 1, below)


def knob(m, x, y, z, n=2, depth=.8):
    face = img(n, n, (*STEEL[1], 255))
    put(face, 0, 0, STEEL[3])
    put(face, n - 1, 0, COPPER_L)
    put(face, n - 1, n - 1, STEEL[0])
    m.cube([x, y, z - depth], [x + n, y + n, z], flat(STEEL[1]), north=face)


def outputs(i, stereo=True):
    """The back of the player: its left and right outputs, colour-marked only in stereo."""
    for x0, side in ((i.width // 2 - 5, BLUE), (i.width // 2 + 2, ORANGE)):
        jack(i, x0, i.height // 2 - 1, side if stereo else None, COPPER)
    return i


def media_player(lit=False, frame=None):
    """The player; with a frame, its screen shows that frame of the bouncing bars."""
    m = Model()
    f = rubber(16, 6, 3)
    screen(f, 7, 1, 6, 4, lit and frame is None)
    if frame is not None:
        bouncing_bars(f, frame, 8, 3, 2, 2, GLOW)
    keys(f, 2, 2)
    up = rubber(16, 13, 12)
    for y in range(2, 6, 2):
        for x in range(4, 12):
            put(up, x, y, (16, 17, 20))
    for y, row in enumerate(EQ_LOGO):
        for x, c in enumerate(row):
            if c == "#":
                put(up, 4 + x, 7 + y, eq_color(x, y))
    knob(m, 1.5, 2, 2)
    m.cube([0, 0, 2], [16, 6, 15], rubber, north=Face(f, "front"), up=up.rotate(180),
           south=Face(outputs(rubber(16, 6, 4)), "back"))
    for x in (0, 15):
        m.cube([x, 0, 1.5], [x + 1, 6, 2], steel)
    return m


def truss():
    m = Model()
    for x in (3, 11.6):
        for z in (3, 11.6):
            m.cube([x, 1, z], [x + 1.4, 15, z + 1.4], steel)
    m.cube([2, 0, 2], [14, 1, 14], steel)
    m.cube([2, 15, 2], [14, 16, 14], steel)
    for k in (3.4, 12.0):  # two crossed braces per side, one slightly behind the other
        for angle, d in ((45, 0), (-45, .05)):
            m.cube([2.6, 7.6, k + d], [13.4, 8.4, k + d + .6], steel,
                   rotation={"origin": [8, 8, k], "axis": "z", "angle": angle})
            m.cube([k + d, 7.6, 2.6], [k + d + .6, 8.4, 13.4], steel,
                   rotation={"origin": [k, 8, 8], "axis": "x", "angle": angle})
    return m


def square(m, r, y0, y1, mat, open_ends=""):
    """A square section around the axis, without its {@code open_ends}: t for the top face, b for the bottom one."""
    sides = ["north", "south", "east", "west"] + ["up"] * ("t" not in open_ends) + ["down"] * ("b" not in open_ends)
    m.cube([8 - r, y0, 8 - r], [8 + r, y1, 8 + r], mat, only=sides)


def tripod_part(height, part):
    """One block of the tripod: sections growing thinner, with a copper ring at each joint."""
    m = Model()
    last = part == height - 1
    r = 1.2 - .25 * part
    if part == 0:
        for b in (0, 120, 240):
            m.cube([7.3, -2.2, 7.3], [8.7, 10, 8.7], rubber, rotation={"origin": [8, 10, 8], "x": 34, "y": b, "z": 0})
            m.cube([7.5, -1.3, 7.5], [8.5, 4.7, 8.5], steel, rotation={"origin": [8, 4.7, 8], "x": 62, "y": b, "z": 0})
        square(m, 1, 3, 10, steel)
        square(m, 1.4, 4, 5.4, flat(COPPER))
        square(m, 1.6, 9, 11, rubber)
    square(m, r, 11 if part == 0 else 0, 15 if last else 16, steel, "tb")
    if part:
        square(m, r + .6, 0, .5, flat(COPPER), "b")
    if last:
        m.cube([4, 15, 4], [12, 16, 12], rubber)
    else:
        square(m, r - .25 + .6, 15, 16, flat(COPPER), "t")
    return m


TRIPOD = {"base": (2, 0), "base_top": (1, 0), "mid": (3, 1), "mid_top": (2, 1), "top": (3, 2)}


def tripod_parts():
    return {name: tripod_part(*key) for name, key in TRIPOD.items()}


SPEAKERS = {"rubber_top": (rubber_top, rubber), "molded_top": (molded_top, shell), "rubber_sub": (rubber_sub, rubber),
            "molded_sub": (molded_sub, shell)}


# --- Icons ---
def front(m):
    """The model seen from the front, one pixel per model unit."""
    i = img(16, 16)
    for c in sorted(m.cubes, key=lambda c: -c.start[2]):
        n = c.faces["north"]
        n = n.image if isinstance(n, Face) else n
        w, h = max(1, round(c.end[0] - c.start[0])), max(1, round(c.end[1] - c.start[1]))
        n = n if n.size == (w, h) else n.resize((w, h), 0)
        i.alpha_composite(n, (max(0, math.floor(16 - c.end[0])), max(0, math.floor(16 - c.end[1]))))
    return i


def grille_layer(shape):
    """The tinted layer of an icon: its grille alone, without the logo in front of it."""
    m = shape(True)
    logos = [c for c in m.cubes if list(c.faces) == ["north"]]
    out = Model()
    out.cubes = [c for c in m.cubes if c not in logos and isinstance(c.faces["north"], Face)]
    i = front(out)
    i.paste((0, 0, 0, 0), mask=logo_mask(logos))
    return i


def logo_mask(logos):
    m = Model()
    m.cubes = logos
    return front(m).getchannel("A")


def overlay_layer(shape):
    i = front(shape(True))
    i.paste((0, 0, 0, 0), mask=grille_layer(shape).getchannel("A"))
    return i


def bars(x0, base):
    i = img(16, 16)
    for x, hg in ((0, 1), (2, 3), (4, 2)):
        for d in range(hg):
            put(i, x0 + x, base - d, COPPER_L if d == hg - 1 else COPPER)
    return i


def grille_item():
    i = img(16, 16)
    i.alpha_composite(grille(14, 14), (1, 1))
    i.paste((0, 0, 0, 0), mask=bars(5, 8).getchannel("A"))
    return i


def line(i, x0, y0, x1, y1, c):
    n = max(abs(x1 - x0), abs(y1 - y0))
    for k in range(n + 1):
        x, y = round(x0 + (x1 - x0) * k / n), round(y0 + (y1 - y0) * k / n)
        put(i, x, y, tuple(max(0, v - (8 if (k * 3) % 4 == 0 else 0)) for v in c))


def rect(i, x0, y0, x1, y1, pal):
    """Filled plate, lit on its top and left edges, with a little grain."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            k = 3 if y == y0 or x == x0 else 0 if y == y1 or x == x1 else 2 if (x * 7 + y * 5) % 5 == 0 else 1
            put(i, x, y, pal[k])


def truss_icon():
    i = img(16, 16)
    for y0, y1 in ((2, 7), (8, 13)):
        line(i, 5, y0, 10, y1, STEEL[2])
        line(i, 10, y0, 5, y1, STEEL[1])
    for y in range(1, 15):
        for x, k in ((3, 4), (4, 2), (11, 3), (12, 1)):
            put(i, x, y, STEEL[max(0, k - (y % 5 == 0))])
    for y0 in (0, 14):
        rect(i, 2, y0, 13, y0 + 1, STEEL[1:])
    for x in range(5, 11):
        put(i, x, 7, STEEL[2])
        put(i, x, 8, STEEL[0])
    return i


def player_icon(lit):
    i = img(16, 16)
    i.alpha_composite(front(media_player(lit)).crop((0, 10, 16, 16)), (0, 5))
    return i


# --- What gen_textures writes ---
def cable_wire():
    """The wire of the cable: a coil of two turns, grey, tinted in game."""
    i = img(16, 16)
    w = [tuple(int(255 * k) for _ in range(3)) for k in (.5, .64, .78, .92)]
    for y in range(16):
        for x in range(16):
            dx, dy = x + .5 - 7, y + .5 - 7
            d, l = math.hypot(dx, dy), -(dx + dy) / (6.4 * 1.41)
            if not 2.8 <= d <= 6.4:
                continue
            if 4.1 <= d < 5:
                t = 0
            elif d < 4.1:
                t = 1 if l > -.2 else 2 if l < -.6 else 1
            else:
                t = 2 if l > .3 else 1 if l > -.35 else 0
                t = min(3, t + (1 if (x * 3 + y * 5) % 7 == 0 and l > 0 else 0))
            put(i, x, y, w[t])
    for x, y, t in CABLE_END:
        put(i, x, y, w[t])
    return i


def cable_copper():
    """The tie and the plug of the cable."""
    i = img(16, 16)
    for y in range(5):
        put(i, 6, y, CABLE_COPPER[4 if y < 2 else 3])
        put(i, 7, y, CABLE_COPPER[3 if y < 1 else 2 if y < 4 else 1])
    for dx, dy, k in ((0, 0, 4), (1, 0, 3), (0, 1, 2), (1, 1, 1)):
        put(i, 13 + dx, 13 + dy, CABLE_COPPER[k])
    return i


def tripod_icon():
    i = img(16, 16)
    for x0, x1, y1, pal in ((6, 1, 14, (4, 2)), (8, 13, 14, (3, 1)), (7, 7, 15, (3, 1))):
        n = y1 - 8
        for k in range(n + 1):
            for j in range(2):
                c = ICON_RUBBER[pal[j]]
                put(i, round(x0 + (x1 - x0) * k / n) + j, 8 + k,
                    tuple(max(0, v - (8 if (k * 3 + j) % 4 == 0 else 0)) for v in c))
    for y in range(2, 7):
        put(i, 7, y, STEEL[4 if y % 3 else 3])
        put(i, 8, y, STEEL[2 if y % 4 else 1])
    rect(i, 6, 6, 9, 8, ICON_RUBBER)
    put(i, 10, 7, COPPER_L)
    put(i, 11, 7, COPPER)
    for x in range(4, 12):
        put(i, x, 0, ICON_RUBBER[4 if x < 9 else 3])
        put(i, x, 1, ICON_RUBBER[1 if x < 10 else 0])
    for x in (1, 2, 13, 14):
        put(i, x, 15, ICON_RUBBER[0])
    return i


def speaker_sheet(shape, mat):
    return pack([shape(True), shape(False)], mat)


def speaker_textures(name, shape, mat):
    """The textures of a speaker drawn by {@code shape(covered, led)}."""
    return {name: lambda: speaker_sheet(shape, mat)[0],
            f"{name}_grille": lambda: shape(True).textures()["grille"],
            f"{name}_back": lambda: shape(True).textures()["back"],
            f"{name}_back_on": lambda: shape(True, LED_LIT).textures()["back"]}


def speaker_icons(name, shape):
    """Its icon: the grille, tinted in game, under the rest, or the front without it."""
    return {name: lambda: grille_layer(shape), f"{name}_overlay": lambda: overlay_layer(shape),
            f"{name}_bare": lambda: front(shape(False))}


def block_textures():
    out = {"speaker_truss": lambda: pack([truss()], steel)[0],
           "speaker_tripod": lambda: pack(list(tripod_parts().values()), steel)[0],
           "media_player": lambda: pack([media_player()], rubber)[0],
           "media_player_front": lambda: media_player().textures()["front"],
           "media_player_front_on": lambda: media_player(True).textures()["front"],
           "media_player_back": lambda: media_player().textures()["back"],
           "media_player_back_mono": lambda: padded(outputs(rubber(16, 6, 4), stereo=False), media_player().spot("back"))}
    for name, (shape, mat) in SPEAKERS.items():
        out |= speaker_textures(name, shape, mat)
    return out


def icons():
    out = {"speaker_truss": truss_icon, "speaker_tripod": tripod_icon, "speaker_grille": grille_item, "speaker_grille_overlay": lambda: bars(5, 8),
           "audio_cable": cable_wire, "audio_cable_overlay": cable_copper,
           "media_player": lambda: player_icon(False), "media_player_on": lambda: player_icon(True)}
    for name, (shape, _) in SPEAKERS.items():
        out |= speaker_icons(name, shape)
    return out


# The cable clip's copper, 4 x 4 at (12, 12): copper block tones, lit from the top left.
CLIP_GRAIN = [[7, 6, 6, 5], [6, 5, 4, 4], [5, 6, 3, 2], [4, 3, 2, 0]]


def cable_entity():
    """The hanging cable: its sheath above (grey, tinted in game, a light twist every few pixels), the copper tip of
    its plug below, drawn one texel per pixel: the tip's end (3 x 3, its pin hole dark) at (0, 8), its sides as a
    3 x 1 strip at (4, 8) and a 1 x 3 strip at (8, 8), and the clips' grained copper (4 x 4) at (12, 12). The plug's body takes the sheath, tinted like the cable."""
    i = img(16, 16)
    sheath = [tuple(int(255 * k) for _ in range(3)) for k in (.74, .82, .9, .97)]
    for y in range(8):
        for x in range(16):
            t = 3 if x == 0 else 0 if x == 15 else 2 if (x + 2 * y) % 5 == 0 else 1
            put(i, x, y, sheath[t])
    cu = VANILLA_COPPER
    for y in range(8, 16):
        for x in range(16):
            put(i, x, y, cu[3 if (x + y) % 3 else 2])
    end = [[cu[6], cu[7], cu[5]], [cu[5], PIN_HOLE, cu[3]], [cu[4], cu[2], cu[0]]]
    for y, row in enumerate(end):
        for x, c in enumerate(row):
            put(i, x, 8 + y, c)
    for x, c in enumerate((cu[6], cu[5], cu[3])):
        put(i, 4 + x, 8, c)
    for y, c in enumerate((cu[6], cu[4], cu[2])):
        put(i, 8, 8 + y, c)
    for y, row in enumerate(CLIP_GRAIN):
        for x, k in enumerate(row):
            put(i, 12 + x, 12 + y, cu[k])
    return i


BLOCKS = block_textures()
ANIMATED = {"media_player_front_playing": (
    lambda: [media_player(True, t).textures()["front"] for t in range(FRAMES)], FRAMETIME)}
ITEMS = icons()
ENTITY = {"cable": cable_entity}


def write_speaker(name, shape, mat):
    """Writes the models of a speaker, with and without its grille, and its Blockbench source."""
    sheet, spots = speaker_sheet(shape, mat)
    for suffix, covered in (("", True), ("_bare", False)):
        write_model(name, suffix, shape(covered), spots)
    write_source(name, shape(True), spots, sheet | shape(True).textures())


def write_models():
    """Writes the block models and their Blockbench sources."""
    for name, (shape, mat) in SPEAKERS.items():
        write_speaker(name, shape, mat)
    for name, shape, mat in (("speaker_truss", truss, steel), ("media_player", media_player, rubber)):
        sheet, spots = pack([shape()], mat)
        write_model(name, "", shape(), spots)
        write_source(name, shape(), spots, sheet | shape().textures())
    sheet, spots = pack(list(tripod_parts().values()), steel)
    for part, model in tripod_parts().items():
        write_model("speaker_tripod", f"_{part}", model, spots)
        write_source(f"speaker_tripod_{part}", model, spots, sheet)
    print("wrote the models of", ", ".join([*SPEAKERS, "speaker_tripod", "speaker_truss", "media_player"]))


if __name__ == "__main__":
    write_models()
