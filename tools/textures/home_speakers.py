"""The home speakers: the bookshelf speaker, the tower and the home sub, in each of the 12 vanilla woods, each wood with
its own drivers. Block textures for gen_textures and, with `python tools/textures/home_speakers.py`, the block models
and their Blockbench sources; `--check` checks the written models. Ported from the proposals the user picked
(per-wood designs, woven grille, three-bar logo); the plank tones are measured on the vanilla planks of the local jar.
Texel density is 16 per block, one pixel per model unit."""
from __future__ import annotations

import functools
import json
import math
import random
import sys

from folders import block_ref
from block_model import ASSETS, Face, Model, img, pack, padded, put, write_source, write_model
from linked_speakers import CONE, COPPER, COPPER_CONE, COPPER_L, GRILLE_Z, LOGO_Z, RUBBER, STEEL, disc, horn, socket
from materials import vanilla

WOODS = "oak spruce birch jungle acacia dark_oak mangrove cherry pale_oak bamboo crimson warped".split()
KINDS = ("bookshelf_speaker", "tower_speaker", "home_sub")
IDS = [f"{wood}_{kind}" for wood in WOODS for kind in KINDS]
# The two rear sockets of each kind, as in SocketSpots (pixels, facing north): x of socket 0, x of socket 1, y.
SOCKETS = {"bookshelf_speaker": (10, 6, 4), "tower_speaker": (10, 6, 6), "home_sub": (10.5, 5.5, 4.5)}

BLACK = [(20, 20, 23), (26, 26, 30), (31, 31, 36), (36, 37, 42), (42, 43, 49), (50, 51, 58), (60, 62, 70)]
CREAM = [(150, 140, 118), (172, 162, 138), (190, 180, 156), (206, 197, 174), (222, 214, 192), (232, 226, 206),
         (240, 236, 220)]
PAPER = [(112, 92, 62), (140, 118, 84), (166, 142, 104), (192, 170, 128), (216, 198, 156)]
ALU = [(104, 108, 116), (132, 137, 145), (160, 165, 172), (188, 192, 198), (216, 219, 224)]
RED = [(90, 26, 28), (128, 40, 40), (162, 58, 52), (192, 82, 70), (220, 112, 96)]
GOLD = (232, 186, 60)
SILVER = ((216, 219, 224), (132, 137, 145))
EMBER = (255, 160, 70)
TEAL_DIM = (52, 170, 150)
HOLE = (16, 15, 18)
GLOW = [HOLE, (24, 70, 66), (36, 118, 106), TEAL_DIM, (96, 214, 190), (170, 250, 228)]
LIT_FRAMES = 8  # the warped glow's animation, five ticks a frame
GLOWING_WOODS = ("warped",)  # lit from the player: their bare fronts flicker
ROSE = [(150, 84, 102), (204, 128, 148), (222, 150, 168)]
MESH = [(40, 42, 48), (58, 61, 68), (78, 82, 90)]
WHITE = (255, 255, 255)  # the grille is woven in grey and tinted in game


# --- Woods ---
@functools.cache
def palette(wood):
    """Seven tones, darkest first, picked from the vanilla planks."""
    cols = sorted(set(vanilla(f"block/{wood}_planks").convert("RGB").get_flattened_data()), key=sum)
    return tuple(cols[round(i * (len(cols) - 1) / 6)] for i in range(7))


def mix(a, b, t):
    return [tuple(round(x * (1 - t) + y * t) for x, y in zip(c, d)) for c, d in zip(a, b)]


def light(pal):
    """The light front: cream with a little of the wood."""
    return mix(CREAM, [pal[3]] * 7, .4)


def veneer(pal, grain=True):
    """A veneer: mid tones with short grain streaks, top and left edges lit, bottom and right edges dark."""
    def make(w, h, seed=3):
        r = random.Random(seed * 31 + w * 7 + h)
        i = img(w, h)
        for y in range(h):
            for x in range(w):
                put(i, x, y, pal[3] if r.random() < .6 else pal[r.choice((2, 4))])
        for _ in range((w * h) // 6 if grain else 0):
            y, x0, n, k = r.randrange(h), r.randrange(w), r.randint(2, 5), r.choice((1, 2, 5))
            for x in range(x0, min(w, x0 + n)):
                put(i, x, y, pal[k])
        for x in range(w):
            put(i, x, 0, pal[5])
            put(i, x, h - 1, pal[1])
        for y in range(h):
            put(i, 0, y, pal[5] if y < h - 1 else pal[1])
            put(i, w - 1, y, pal[0])
        return i
    return make


# --- Drivers and front parts ---
def ring_pixels(i, cx, cy, r):
    """The pixels of a disc, with their distance to the centre and how lit they are (+1 top left)."""
    for y in range(i.height):
        for x in range(i.width):
            dx, dy = x + .5 - cx, y + .5 - cy
            d = math.hypot(dx, dy)
            if d <= r:
                yield x, y, d, -(dx + dy) / (r * 1.41)


def dome(i, cx, cy, r):
    """A dome tweeter: steel ring and copper dome."""
    disc(i, cx, cy, r, COPPER_CONE, ring=False, cap=r)
    put(i, int(cx - 1), int(cy - 1), COPPER_L)


def woofer(i, cx, cy, r, cone=CONE):
    disc(i, cx, cy, r, cone, cap=r * .32)


def coax(i, cx, cy, r, wood=None):
    """A paper cone with a copper dome; `wood` (a palette) turns its steel ring into wood."""
    woofer(i, cx, cy, r, PAPER)
    dome(i, cx, cy, max(1.2, r * .35))
    if wood:
        for y in range(i.height):
            for x in range(i.width):
                dx, dy = x + .5 - cx, y + .5 - cy
                d, lit = math.hypot(dx, dy), -(dx + dy) / (r * 1.41)
                if r - 1.1 < d <= r:
                    put(i, x, y, wood[5] if lit > .2 else wood[3] if lit > -.4 else wood[2])


def ribbon(i, cx, cy, h):
    for y in range(round(cy - h / 2), round(cy + h / 2)):
        for x in (round(cx) - 1, round(cx)):
            edge = y in (round(cy - h / 2), round(cy + h / 2) - 1)
            put(i, x, y, STEEL[3] if edge else (40, 42, 48) if x < cx else (70, 74, 82))
        put(i, round(cx) - 2, y, STEEL[1])
        put(i, round(cx) + 1, y, STEEL[1])


def port(i, cx, cy, r):
    for x, y, d, _ in ring_pixels(i, cx, cy, r):
        put(i, x, y, STEEL[1] if d > r - .8 else HOLE)


def slot(i, cx, cy, w, glow=None):
    for x in range(round(cx - w / 2), round(cx + w / 2)):
        put(i, x, round(cy) - 1, STEEL[1])
        put(i, x, round(cy), glow or HOLE)


def slot_horn(i, cx, cy):
    """The acacia pod's horn over the whole face: an even steel rim, cone walls and a centred dark slot."""
    w, h = i.size
    for y in range(h):
        for x in range(w):
            if x in (0, w - 1) or y in (0, h - 1):
                c = STEEL[2]
            elif 1 < x < w - 2:
                c = (12, 12, 15)
            else:
                c = CONE[3] if x == 1 else CONE[1]
            put(i, x, y, c)


def band(i, x0, x1):
    for y in range(i.height):
        for x in range(x0, x1):
            put(i, x, y, CONE[1] if x in (x0, x1 - 1) else CONE[0])


def hornc(i, cx, cy, w, h):
    horn(i, round(cx - w / 2), round(cy - h / 2), w, h)


def clean_color(d, lit, r, cone, cap, capr, ringc):
    if d > r - 1:
        return ringc[0 if lit > .2 else 1] if ringc else STEEL[3] if lit > .2 else STEEL[1] if lit > -.3 else STEEL[0]
    if d > r - 1.9 and r >= 3.6:
        return RUBBER[2] if lit > 0 else RUBBER[0]
    if d > capr:
        return cone[3] if lit > .25 else cone[2] if lit > -.2 else cone[1]
    return cap or cone[4]


def clean(i, cx, cy, r, cone=CONE, cap=None, capr=.8, ringc=None):
    """A crisp driver without noise: steel ring, rubber roll, cone lit from the top left, small dust cap."""
    for x, y, d, lit in ring_pixels(i, round(cx), round(cy), r):  # fronts are even-width: round is the middle
        put(i, x, y, clean_color(d, lit, r, cone, cap, capr, ringc))


def twinkle(x, y, frame, near):
    """The glow of one hole in an animation frame: flickering at random, weaker away from the drivers."""
    return GLOW[random.Random(x * 97 + y * 31 + frame * 7).choice((2, 3, 3, 4, 4, 5) if near else (1, 1, 2, 2, 3))]


def cover(i, inset, base, hole, glows=(), frame=None):
    """A cover over the front: woven cloth (hole=None) or perforated metal with glowing holes in `glows`,
    every hole flickering in animation `frame` when it is set."""
    h = i.height
    for y in range(inset, h - inset):
        for x in range(inset, i.width - inset):
            if x in (inset, i.width - inset - 1) or y in (inset, h - inset - 1):
                c = base[0]
            elif hole is None:
                c = base[1 + (x + y) % 2]
            elif x % 2 == 1 and y % 2 == 1:
                lit = any(math.hypot(x + .5 - gx, y + .5 - (h - gu)) <= gr for gx, gu, gr in glows)
                c = twinkle(x, y, frame, lit) if frame is not None else GLOW[1]  # the dimmest glow while off
            else:
                c = base[2]
            put(i, x, y, c)


PAINT = {"a": slot_horn, "w": woofer, "t": dome, "c": coax, "r": ribbon, "p": port, "s": slot, "h": hornc, "k": clean}


def front_maker(base, parts, frame=None):
    """The light front with its parts; each part is (kind, cx, up, *args) with `up` measured from the bottom."""
    def make(w, h, seed=3):
        i = base(w, h, seed)
        for kind, *a in parts:
            if kind == "b":
                band(i, *a)
            elif kind == "g":
                cover(i, *a, frame=frame)
            else:
                cx, up, *rest = a
                PAINT[kind](i, cx, h - up, *rest)
        return i
    return make


# --- Grille and logo ---
LOGO3 = ["..#..", "..#.#", "#.#.#"]  # the equaliser cut down to three bars


def logo3(m, cx, top, z):
    """The three-bar copper equaliser in front of the grille, centred on cx."""
    for x in range(len(LOGO3[0])):
        lit = [y for y, row in enumerate(LOGO3) if row[x] == "#"]
        if not lit:
            continue
        bar = img(1, len(lit))
        for k, _ in enumerate(lit):
            put(bar, 0, k, COPPER_L if k == 0 else COPPER)
        east = cx + len(LOGO3[0]) / 2 - x
        m.cube([east - 1, top - lit[-1] - 1, z - LOGO_Z], [east, top - lit[0], z - GRILLE_Z], None, only=["north"],
               north=bar)


def weave(w, h, dye):
    """The woven grille: a checkered weave varied at random so that no diagonal shows."""
    rnd = random.Random(w * 31 + h)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            g = (229 if rnd.random() < .75 else 212) if (x + y) % 2 == 0 else (186 if rnd.random() < .8 else 178)
            put(i, x, y, tuple(round(c * g / 255) for c in dye))
    return i


# --- Cabinets ---
def back(pal, x0, top, w, h, sockets):
    """The rear: the cabinet's wood, a steel plate and the two sockets at their SocketSpots, joined in copper.
    The wide sub takes the linked speakers' sockets; the narrow cabinets take smaller ones."""
    i = veneer(pal)(w, h, 9)
    sx0, sx1, sy = sockets
    rows = [y for y in range(h) if abs(top - y - .5 - sy) < 1.5]
    if w < 12:
        return narrow_back(i, [round(c - x0) - 1 for c in (sx1, sx0)], rows[:2])
    cols = [[x for x in range(w) if abs(x0 + x + .5 - c) < 1.5] for c in (sx0, sx1)]
    left, right = min(map(min, cols)), max(map(max, cols))
    for y in range(rows[0] - 1, rows[0] + 4):  # a bar, the 3 rows of the sockets, a bar
        for x in range(left - 1, right + 2):
            put(i, x, y, STEEL[2] if y in (rows[0] - 1, rows[0] + 3) else STEEL[0])
    for c in cols:  # the same sockets as the linked speakers'
        socket(i, c[0], rows[0])
    gap = sorted(set(range(left, right + 1)) - set(cols[0]) - set(cols[1]))
    for x, c in zip(gap, (COPPER, COPPER_L)):
        put(i, x, rows[1], c)
    return i


def narrow_back(i, lefts, rows):
    """A full-width plate with two 2x2 sockets starting at columns `lefts` and copper between them."""
    for y in range(rows[0] - 1, rows[-1] + 2):
        for x in range(i.width):
            put(i, x, y, STEEL[2] if y == rows[0] - 1 else STEEL[0])
    for x0 in lefts:
        for dx in range(2):
            for dy in range(2):
                put(i, x0 + dx, rows[0] + dy, STEEL[3] if (dx + dy) % 2 == 0 else HOLE)
    mid = i.width // 2 - 1
    put(i, mid, rows[0], COPPER)
    put(i, mid + 1, rows[0], COPPER_L)
    return i


def feet_of(m, kind, pal, x0, z0, w, d, lift):
    if kind == "plinth":
        m.cube([x0 - 1, 0, z0 - 1], [x0 + w + 1, lift, z0 + d + 1], plinth)
    elif kind in ("feet", "legs", "spikes"):
        tone = pal[0] if kind == "legs" else STEEL[0 if kind == "feet" else 3]
        for x in (x0 + .5, x0 + w - 1.5):
            for z in (z0 + .5, z0 + d - 1.5):
                m.cube([x, 0, z], [x + 1, lift, z + 1], lambda a, b: img(a, b, (*tone, 255)))


def rim(face, pal):
    """The icon front's 1 px rim in the cabinet's wood, lit top and left, with or without the grille."""
    w, h = face.size
    for x in range(w):
        put(face, x, 0, pal[4])
        put(face, x, h - 1, pal[1])
    for y in range(h):
        put(face, 0, y, pal[4] if y < h - 1 else pal[1])
        put(face, w - 1, y, pal[1])


def plinth(w, h, seed=5):
    """The black plinth: close tones speckled like blackstone, no lit edge (it would streak the 1 px sides)."""
    r = random.Random(seed * 31 + w * 7 + h)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, BLACK[r.choice((1, 2, 2, 3))])
    return i


def speaker(m, pal, sockets, covered, w, h, d, parts, feet="none", lift=0, cap=False, tall=False, frame=None,
            own_front=False):
    """One cabinet centred on x = 8, its front w x h, `lift` pixels above the ground on its feet; the front is
    its own texture when `own_front` (it changes when lit), drawn in animation `frame` when one is given."""
    x0, z0 = 8 - w / 2, 8.5 - d / 2
    front = front_maker(veneer(light(pal), False), parts, frame)(w, h)
    front = Face(front, "front") if own_front else front
    m.cube([x0, lift, z0], [x0 + w, lift + h, z0 + d], veneer(pal), north=front,
           south=back(pal, x0, lift + h, w, h, sockets))
    feet_of(m, feet, pal, x0, z0, w, d, lift)
    if covered:  # inset half a pixel; `tall` grilles reach top and bottom to hide a dark front
        gw, gh, dy = w - 1, h if tall else h - 1, 0 if tall else .5
        weave_ = weave(gw, gh, WHITE)
        sides = dict(north=Face(weave_, "grille", True), east=Face(weave_, "grille", True, (0, 0, 1, gh)),
                     west=Face(weave_, "grille", True, (gw - 1, 0, gw, gh)),
                     up=Face(weave_, "grille", True, (0, 0, gw, 1)), down=Face(weave_, "grille", True, (0, gh - 1, gw, gh)))
        m.cube([x0 + .5, lift + dy, z0 - .5], [x0 + w - .5, lift + h - dy, z0], None, only=list(sides), **sides)
        logo3(m, 8, lift + h - 2, z0 - .5)
    if cap:
        m.cube([x0 - .5, lift + h, z0 - .5], [x0 + w + .5, lift + h + 1, z0 + d + .5],
               lambda a, b: img(a, b, (*pal[0], 255)))


def pod(m, pal, y0, w, h, d, parts):
    """A small black box on top of the cabinet, holding a horn."""
    x0, z0 = 8 - w / 2, 8.5 - d / 2
    m.cube([x0, y0, z0], [x0 + w, y0 + h, z0 + d], veneer(BLACK, False),
           north=front_maker(veneer(light(pal), False), parts)(w, h))


# Each wood: its bookshelf speaker, tower and home sub as (w, h, d, parts, options).
JUNGLE = palette("jungle")  # the jungle drivers sit in wooden rings
DESIGNS = {
    "oak": [  # classic: copper cones, round port; drivers on whole pixels so their noise stays even
        (8, 11, 9, [("w", 4, 4, 3.3, COPPER_CONE), ("t", 4, 9, 1.5)], {}),
        (8, 23, 8, [("t", 4, 20.5, 1.5), ("w", 4, 15, 3.2, COPPER_CONE), ("w", 4, 8, 3.2, COPPER_CONE),
                    ("p", 4, 3, 1.3)], dict(feet="plinth", lift=1)),
        (12, 11, 12, [("w", 6, 6, 4.6, COPPER_CONE), ("s", 6, 1.2, 8)], dict(feet="feet", lift=1))],
    "spruce": [  # studio: horn and black cones
        (8, 12, 9, [("h", 4, 9.2, 6, 4), ("k", 4, 3.9, 3.3)], {}),
        (8, 23, 9, [("h", 4, 19.5, 6, 5), ("k", 4, 12.6, 3.6), ("k", 4, 5.2, 3.6), ("s", 4, 1, 6)],
         dict(feet="spikes", lift=1)),
        (12, 12, 12, [("k", 6, 7, 4.8), ("s", 6, 1.5, 10)], dict(feet="spikes", lift=1))],
    "birch": [  # Scandinavian: aluminium, tall legs
        (8, 9, 8, [("k", 4, 3.8, 3.3, ALU, STEEL[1]), ("t", 4, 7.8, 1.2)], dict(feet="legs", lift=3)),
        (8, 20, 8, [("t", 4, 17.5, 1.4), ("k", 4, 12.5, 3, ALU, STEEL[1]), ("k", 4, 6, 3, ALU, STEEL[1])],
         dict(feet="legs", lift=3)),
        (12, 10, 12, [("k", 6, 5, 4.3, ALU, STEEL[1])], dict(feet="legs", lift=3))],
    "jungle": [  # coaxial: paper cones in wooden rings
        (8, 10, 9, [("c", 4, 5.6, 3.6, JUNGLE)], {}),
        (8, 23, 8, [("c", 4, 17, 3.3, JUNGLE), ("c", 4, 8.5, 3.3, JUNGLE)],
         dict(feet="plinth", lift=1)),
        (12, 11, 12, [("c", 6, 5.2, 4.6, JUNGLE)], dict(feet="feet", lift=1))],
    "acacia": [  # copper horn in a pod on top
        (8, 8, 9, [("w", 4, 4, 3.3, COPPER_CONE)], dict(pod=(8, 4, 7, [("a", 4, 2)]))),
        (8, 19, 8, [("w", 4, 13.5, 3.2, COPPER_CONE), ("w", 4, 6.5, 3.2, COPPER_CONE), ("p", 4, 2, 1)],
         dict(feet="plinth", lift=1, pod=(8, 4, 7, [("a", 4, 2)]))),
        (12, 11, 12, [("w", 6, 5.5, 5, COPPER_CONE)], dict(feet="feet", lift=1))],
    "dark_oak": [  # monitor: gold dust caps, a cap on top
        (8, 12, 9, [("k", 4, 8.6, 3.2, CONE, GOLD), ("t", 4, 3.2, 1.3)], dict(cap=True)),
        (8, 23, 8, [("t", 4, 20.5, 1.3), ("k", 4, 15.5, 3.2, CONE, GOLD),
                    ("k", 4, 8.5, 3.2, CONE, GOLD), ("s", 4, 3, 5)], dict(feet="plinth", lift=1, cap=True)),
        (12, 11, 12, [("k", 6, 6, 4.6, CONE, GOLD), ("s", 6, 1.3, 8)], dict(feet="feet", lift=1, cap=True))],
    "mangrove": [  # red cones, dark dust caps
        (8, 11, 9, [("k", 4, 4.5, 3.4, RED, CONE[1]), ("t", 4, 9.3, 1.3)], {}),
        (8, 23, 8, [("t", 4, 20.8, 1.3), ("k", 4, 15, 3.2, RED, CONE[1]), ("k", 4, 7.5, 3.2, RED, CONE[1]),
                    ("p", 4, 2.4, 1)], dict(feet="plinth", lift=1)),
        (12, 11, 12, [("k", 6, 6, 4.6, RED, CONE[1]), ("s", 6, 1.3, 8)], dict(feet="feet", lift=1))],
    "cherry": [  # retro: pink cloth
        (8, 11, 9, [("g", 1, ROSE, None)], {}),
        (8, 23, 8, [("g", 1, ROSE, None)], dict(feet="legs", lift=2)),
        (12, 11, 12, [("g", 1, ROSE, None)], dict(feet="legs", lift=2))],
    "pale_oak": [  # modern: ribbon tweeter, graphite cones with a silver ring
        (8, 13, 9, [("r", 4, 10, 4), ("k", 4, 4, 3.5, CONE, ALU[4], .8, SILVER)], {}),
        (8, 23, 8, [("r", 4, 17.5, 9), ("k", 4, 8, 3.5, CONE, ALU[4], .8, SILVER), ("s", 4, 2.5, 5)],
         dict(feet="plinth", lift=1)),
        (12, 11, 12, [("k", 6, 6, 4.8, CONE, ALU[4], .8, SILVER)], dict(feet="feet", lift=1))],
    "bamboo": [  # black band and small drivers
        (8, 11, 9, [("b", 1, 7), ("t", 4, 9.2, 1.2), ("w", 4, 5.5, 2.4), ("w", 4, 1.9, 1.6)], {}),
        (8, 23, 8, [("b", 1, 7), ("t", 4, 21, 1.2), ("w", 4, 17, 2.2), ("w", 4, 12.5, 2.2),
                    ("w", 4, 8, 2.2), ("w", 4, 3.5, 2.2)], dict(feet="plinth", lift=1)),
        (12, 11, 12, [("b", 1, 11), ("w", 3.6, 8, 2.5), ("w", 8.4, 8, 2.5), ("w", 3.6, 3, 2.5),
                      ("w", 8.4, 3, 2.5)], dict(feet="feet", lift=1))],
    "crimson": [  # Nether: ember dust caps
        (8, 11, 9, [("t", 4, 9.3, 1.3), ("k", 4, 4.2, 3.3, CONE, EMBER)], {}),
        (8, 23, 9, [("t", 4, 21, 1.3), ("k", 4, 16, 3.5, CONE, EMBER), ("k", 4, 8.5, 3.5, CONE, EMBER),
                    ("s", 4, 3, 6, EMBER)], dict(feet="plinth", lift=1)),
        (12, 11, 12, [("k", 6, 6.2, 4.6, CONE, EMBER), ("s", 6, 1.2, 8, EMBER)], dict(feet="feet", lift=1))],
    "warped": [  # Nether: perforated cover, teal glow
        (8, 11, 9, [("g", 1, MESH, HOLE, [(4, 4.5, 3)])], {}),
        (8, 23, 8, [("g", 1, MESH, HOLE, [(4, 16, 2.8), (4, 7.5, 2.8)])], dict(feet="plinth", lift=1)),
        (12, 11, 12, [("g", 1, MESH, HOLE, [(6, 5.5, 4.2)])], dict(feet="feet", lift=1))],
}


@functools.cache
def model(wood, kind, covered, frame=None):
    """The model of one speaker; the tower stands in its lower half, up to 1.5 blocks high. A bare glowing speaker
    has its own front texture, glowing in animation `frame` when one is given."""
    w, h, d, parts, opts = DESIGNS[wood][KINDS.index(kind)]
    opts = dict(opts)
    top = opts.pop("pod", None)
    m = Model()
    speaker(m, palette(wood), SOCKETS[kind], covered, w, h, d, parts, tall=wood == "bamboo", frame=frame,
            own_front=not covered and wood in GLOWING_WOODS, **opts)  # black front
    if top:
        pod(m, palette(wood), opts.get("lift", 0) + h, *top)
    return m


def split(name):
    kind = next(k for k in KINDS if name.endswith(k))
    return name[:-len(kind) - 1], kind


@functools.cache
def sheet(name):
    wood, kind = split(name)
    return pack([model(wood, kind, True), model(wood, kind, False)], veneer(palette(wood)))


def grille_texture(name):
    return padded(model(*split(name), True).named()["grille"])


def block_textures():
    out = {}
    for name in IDS:
        out[name] = lambda n=name: sheet(n)[0]
        out[f"{name}_grille"] = lambda n=name: grille_texture(n)
    return out


BLOCKS = block_textures()
GLOWING = [name for name in IDS if split(name)[0] in GLOWING_WOODS]


def front(name, frame=None):
    return padded(model(*split(name), False, frame).named()["front"])


BLOCKS |= {f"{name}_front": (lambda n=name: front(n)) for name in GLOWING}
ANIMATED = {f"{name}_front_on": (lambda n=name: [front(n, f) for f in range(LIT_FRAMES)], 5) for name in GLOWING}


def write_models():
    """Writes the block models and their Blockbench sources."""
    for name in IDS:
        wood, kind = split(name)
        spots = sheet(name)[1]
        write_model(name, "", model(wood, kind, True), spots)
        write_model(name, "_bare", model(wood, kind, False), spots)
        write_source(name, model(wood, kind, True), spots, sheet(name)[0] | {"grille": grille_texture(name)})
    for wood in WOODS:  # the tower's upper half draws nothing: the lower half holds the whole tower
        top = {"textures": {"particle": block_ref(f"{wood}_tower_speaker_side")}}
        (ASSETS / f"models/block/{wood}_tower_speaker_top.json").write_text(
            json.dumps(top, indent="\t") + "\n", encoding="utf-8", newline="\n")
    print("wrote the models of", len(IDS), "home speakers")


def tinted(name):
    data = json.loads((ASSETS / f"models/block/{name}.json").read_text(encoding="utf-8"))
    return any(f.get("tintindex") == 0 for e in data["elements"] for f in e["faces"].values())


def check():
    """Checks the designs and the written models."""
    assert len(IDS) == 36 and len(set(IDS)) == 36
    assert all(spec[0] in (8, 12) for specs in DESIGNS.values() for spec in specs), "a front is not 8 or 12 wide"
    for name in IDS:
        assert tinted(name), f"{name} has no tinted grille"
        assert not tinted(f"{name}_bare"), f"{name}_bare has a tinted face"
    print("check ok")


if __name__ == "__main__":
    check() if "--check" in sys.argv else write_models()
