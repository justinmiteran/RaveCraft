"""The rave wall: the sub, the mid and the high of a free party, worn black plywood boxes with steel corners. All
original; the user picked each shape and the paint from rounds of rendered proposals. The sub and the high are two
blocks wide: their main block is at x 0..16, the other at x -16..0. The inside is drawn in light grey and takes the
colour of the speaker, like the grille; its chips of bare wood are a second cube at the same place, never tinted."""
from __future__ import annotations

import random

import linked_speakers as ls
from block_model import Cube, Face, Model, Tinted, flat, img, put, write_model, write_source
from line_array import small_driver
from linked_speakers import LED_DARK, steel

BLACK = [(20, 19, 19), (29, 28, 28), (36, 35, 34), (47, 45, 43)]
INSIDE = [(143,) * 3, (189,) * 3, (219,) * 3, (255,) * 3]  # tinted by the game, light so that a dye stays bright
INSIDE_DEFAULT = 0x393735  # the tint of an undyed inside: the black paint the user picked
BARE_WOOD = [(70, 50, 31), (84, 61, 38), (104, 76, 45)]
THROAT, MOUTH_END = (9, 9, 10), (12, 11, 11)
WEAR, LIP_WEAR, EDGE_WEAR, INSIDE_WEAR = .1, .08, .1, .06  # chips per pixel of width and height


# --- The boards ---
def grain(r, tones, w, h, dark=1):
    """Painted plywood: long streaks, some of them in the tone {@code dark}, lit on its top and left edges."""
    i = img(w, h)
    for y in range(h):
        streak = r.choice((1, 1, 1, 2))
        for x in range(w):
            if r.random() < .22:
                streak = r.choice((1, 1, 2, 2, dark))
            put(i, x, y, tones[streak])
    for x in range(w):
        put(i, x, 0, tones[3])
        put(i, x, h - 1, tones[0])
    for y in range(h):
        put(i, 0, y, tones[3 if h > 1 else 2])
        put(i, w - 1, y, tones[0])
    return i


def chip(r, i, wear):
    """Paint knocked off down to the wood, one to three pixels along an edge."""
    w, h = i.size
    for _ in range(round(wear * (w + h))):
        n, c = r.randint(1, 3), r.choice(BARE_WOOD)
        along, far = r.random() < w / (w + h), r.random() < .5
        a = r.randrange(w if along else h)
        for k in range(n):
            put(i, *((a + k, (h - 1) * far) if along else ((w - 1) * far, a + k)), c)


def steel_corners(i):
    for cx, sx in ((0, 1), (i.width - 1, -1)):
        for cy, sy in ((0, 1), (i.height - 1, -1)):
            for dx, dy in ((0, 0), (1, 0), (0, 1), (2, 0), (0, 2), (1, 1)):
                put(i, cx + sx * dx, cy + sy * dy, ls.STEEL[3 if dx + dy == 0 else 2 if cy == 0 else 1])


def board(wear=0, seed=3, corners=False):
    """A black board, chipped, with steel corners on its large faces."""
    def mat(w, h):
        r = random.Random(seed * 100 + w * 17 + h)
        i = grain(r, BLACK, w, h)
        chip(r, i, wear)
        if corners and min(w, h) > 5:
            steel_corners(i)
        return i
    return mat


def painted(m, start, end, sides, shade=1, seed=3, chips=True):
    """Adds a board of the inside: its tinted {@code sides}, then its chips on a cube at the same place, like the side
    of vanilla's grass block."""
    tones = [tuple(min(255, int(v * shade)) for v in c) for c in INSIDE]
    wood = {}

    def mat(w, h):
        r = random.Random(seed * 100 + w * 17 + h)
        paint, bare = grain(r, tones, w, h, dark=0), img(w, h)
        chip(r, bare, INSIDE_WEAR)
        wood[w, h] = bare
        return Tinted(paint)

    m.cube(start, end, mat, only=sides)
    if chips:
        chipped = {side: wood[f.image.size] for side, f in m.cubes[-1].faces.items() if wood[f.image.size].getbbox()}
        if chipped:
            m.cubes.append(Cube(start, end, chipped))


# --- The box ---
def cheek(d, h):
    """The outside of a cheek, with its handle."""
    i = board(WEAR, d, True)(d, h)
    top = 5 if h > 8 else 2
    for x in range(d // 2 - 3, d // 2 + 3):
        for y in range(3):
            put(i, x, top + y, ls.HOLE if y < 2 else BLACK[3])
    return i


def rear(w, h, led):
    """The back board: bare but for the socket plate."""
    return ls.back(board(WEAR, 20, True)(w, h), led)


def box(x0, h, d, seed, led):
    """An open box from {@code x0} to 16, h high and d deep."""
    m = Model()
    w = 16 - x0
    out, lip = board(WEAR, seed, True), board(LIP_WEAR, seed + 1)
    side = cheek(d, h)
    m.cube([x0, 0, 0], [x0 + 1, h, d], out, only=["north", "east", "west", "up", "down"], west=side, east=lip(d, h),
           north=lip(1, h))
    m.cube([15, 0, 0], [16, h, d], out, only=["north", "east", "west", "up", "down"], east=side, west=lip(d, h),
           north=lip(1, h))
    m.cube([x0 + 1, 0, 0], [15, 1, d], out, only=["north", "up", "down"], north=lip(w - 2, 1), up=lip(w - 2, d))
    m.cube([x0 + 1, h - 1, 0], [15, h, d], out, only=["north", "up", "down"], north=lip(w - 2, 1), down=lip(w - 2, d))
    m.cube([x0, 0, d - 1], [16, h, d], out, only=["south"], south=Face(rear(w, h, led), "back"))
    return m


def cover(m, x0, h):
    """The grille, which hides all of the inside: a covered speaker has none."""
    w = 14 - x0
    m.cube([x0 + 1, 1, .15], [15, h - 1, .3], None, only=["north"], north=Face(ls.grille(w, h - 2), "grille", True))
    ls.logo(m, (x0 + 16) / 2, h / 2 + 2, .15)
    return m


# --- What is inside ---
def horn(m, x0, x1, y0, y1, z0, depth, steps, throat):
    """A hollow horn: frames closing in towards a dark throat of {@code throat} pixels, width and height."""
    d = depth / steps
    tx, ty = ((x1 - x0) - throat[0]) / 2, ((y1 - y0) - throat[1]) / 2
    for k in range(steps):
        f = ((k + 1) / steps) ** .8
        ax, ay = tx * f, ty * f
        za, look = z0 + k * d, {"shade": 1.05 - .5 * k / steps, "seed": 11 + k}
        rim = k == 0  # its outer sides stand out of the boards beside it
        painted(m, [x0, y0, za], [x1, y0 + ay, za + d], ["north", "up"], **look)
        painted(m, [x0, y1 - ay, za], [x1, y1, za + d], ["north", "down"], **look)
        painted(m, [x0, y0 + ay, za], [x0 + ax, y1 - ay, za + d], ["north", "east"] + ["west"] * rim, chips=False, **look)
        painted(m, [x1 - ax, y0 + ay, za], [x1, y1 - ay, za + d], ["north", "west"] + ["east"] * rim, chips=False, **look)
    zb = z0 + depth
    m.cube([x0 + tx, y0 + ty, zb - .4], [x1 - tx, y1 - ty, zb], flat(THROAT), only=["north"])


def mouth(m, x0, x1, inner):
    """A tall mouth of the sub, folding in from the cheek; {@code inner} is the side its boards show."""
    for k in range(3):
        w = (x1 - x0) * (k + 1) / 4
        a, b = (x0, x0 + w) if inner == "east" else (x1 - w, x1)
        painted(m, [a, 1, 3 + 3 * k], [b, 15, 13], ["north", inner], 1.1 - .2 * k, 40 + k)
    m.cube([x0, 1, 12.6], [x1, 15, 13], flat(MOUTH_END), only=["north"])


def bullets(m, xs, y, z, n=3):
    """Round tweeters: a steel ring standing out, a dark ring and a copper tip."""
    face = img(n, n, (*ls.STEEL[1], 255))
    for a in range(n):
        put(face, a, 0, ls.STEEL[4])
        put(face, 0, a, ls.STEEL[3])
        put(face, a, n - 1, ls.STEEL[0])
    put(face, n // 2, n // 2, ls.COPPER_L)
    for x in xs:
        m.cube([x, y, z - 1], [x + n, y + n, z], steel, only=["north", "east", "west", "up", "down"], north=face)


# --- The speakers ---
def rave_sub(covered, led=LED_DARK):
    """A large driver between two mouths."""
    m = box(-16, 16, 16, 4, led)
    if covered:
        return cover(m, -16, 16)
    front = board(seed=5)(14, 14)
    small_driver(front, 0, 0, 14)
    m.cube([-7, 1, 1.5], [7, 15, 13], None, only=["north"], north=front)
    for x in (-8, 7):
        painted(m, [x, 1, .5], [x + 1, 15, 13], ["north", "east", "west"])
    mouth(m, -15, -8, "east")
    mouth(m, 8, 15, "west")
    return m


def rave_mid(covered, led=LED_DARK):
    """Two slot horns, one above the other, each split in three."""
    m = box(0, 16, 14, 9, led)
    if covered:
        return cover(m, 0, 16)
    m.cube([1, 7.5, .4], [15, 8.5, 11], board(EDGE_WEAR), only=["north", "up", "down"])
    for y in (1, 8.5):
        horn(m, 1, 15, y, y + 6.5, 1, 9, 4, (4, 2))
        for x in (5, 10):
            m.cube([x, y, 1.5], [x + 1, y + 6.5, 7], board(), only=["north", "east", "west"])
    return m


def rave_high(covered, led=LED_DARK):
    """A flat horn between four bullet tweeters, half a block high."""
    m = box(-16, 8, 11, 14, led)
    if covered:
        return cover(m, -16, 8)
    for x in (-15, 7):
        m.cube([x, 1, 1.5], [x + 8, 7, 7], board(), only=["north"])
    horn(m, -7, 7, 1, 7, .5, 6, 4, (8, 1))
    bullets(m, (-14.5, -10.8, 7.8, 11.5), 2.5, 1.5)
    return m


# --- The icons, flat and larger than life ---
def icon_case(x0, y0, w, h):
    """The front of the box, its corners in steel."""
    i, case = img(16, 16), board(.12, 6)(w, h)
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        put(case, x, y, ls.STEEL[3 if y == 0 else 1])
    i.paste(case, (x0, y0))
    return i


def icon_covered(x0, y0, w, h):
    """The covered icon in two layers: the grille, tinted in game, then the box and the logo."""
    grille, over = img(16, 16), icon_case(x0, y0, w, h)
    grille.paste(ls.grille(w - 2, h - 2), (x0 + 1, y0 + 1))
    over.paste((0, 0, 0, 0), (x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1))
    for y, row in enumerate(ls.EQ_LOGO):
        for x, c in enumerate(row):
            if c == "#":
                put(over, x0 + (w - 7) // 2 + x, y0 + (h - 4) // 2 + y, ls.eq_color(x, y))
    grille.paste((0, 0, 0, 0), mask=over.getchannel("A"))
    return grille, over


def icon_horn(bare, paint, x0, y0, w, h):
    """A horn from the front: a lit rim, a dark wall, the throat."""
    for y in range(h):
        for x in range(w):
            edge = min(x, w - 1 - x, y, h - 1 - y)
            if edge >= 2:
                put(bare, x0 + x, y0 + y, THROAT)
            else:
                put(paint, x0 + x, y0 + y, INSIDE[0 if edge else 3 if y == h - 1 else 2 if x == 0 or y else 1])


def sub_front(bare, paint):
    for y in range(4, 12):
        for k, tone in enumerate((3, 1, 0)):
            put(paint, 1 + k, y, INSIDE[tone])
            put(paint, 14 - k, y, INSIDE[tone])
    ls.disc(bare, 8, 8, 4, cap=1)
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        put(bare, x, y, ls.COPPER_L if (x, y) == (7, 7) else ls.COPPER)


def mid_front(bare, paint):
    for y0 in (2, 8):
        icon_horn(bare, paint, 2, y0, 12, 5)
        for x in (5, 10):
            for y in range(y0, y0 + 5):
                paint.putpixel((x, y), (0, 0, 0, 0))
                put(bare, x, y, BLACK[2])


def high_front(bare, paint):
    icon_horn(bare, paint, 5, 5, 6, 5)
    for x in (1, 3, 11, 13):
        for k, c in enumerate((ls.STEEL[4], ls.STEEL[2], ls.STEEL[2], ls.COPPER_L)):
            put(bare, x + k % 2, 6 + k // 2, c)


def icon_bare(case, front):
    """The bare icon in two layers that never overlap: what keeps its colour, and the inside, tinted in game."""
    bare, paint = icon_case(*case), img(16, 16)
    front(bare, paint)
    bare.paste((0, 0, 0, 0), mask=paint.getchannel("A"))
    return bare, paint


# --- What gen_textures writes ---
SPEAKERS = {"rave_sub": rave_sub, "rave_mid": rave_mid, "rave_high": rave_high}
ICONS = {"rave_sub": ((0, 3, 16, 10), sub_front), "rave_mid": ((1, 1, 14, 14), mid_front),
         "rave_high": ((0, 4, 16, 7), high_front)}  # x, y, width and height of the box


def icons(name):
    case, front = ICONS[name]
    return {name: lambda: icon_covered(*case)[0], f"{name}_overlay": lambda: icon_covered(*case)[1],
            f"{name}_bare": lambda: icon_bare(case, front)[0], f"{name}_bare_paint": lambda: icon_bare(case, front)[1]}


BLOCKS, ITEMS = {}, {}
for _name, _shape in SPEAKERS.items():
    BLOCKS |= ls.speaker_textures(_name, _shape, board())
    ITEMS |= icons(_name)


def write_models():
    """Writes the block models and their Blockbench sources, one with the grille and one with the inside."""
    for name, shape in SPEAKERS.items():
        sheet, spots = ls.speaker_sheet(shape, board())
        for suffix, covered in (("", True), ("_bare", False)):
            model = shape(covered)
            write_model(name, suffix, model, spots)
            write_source(name + suffix, model, spots, sheet | model.textures())
