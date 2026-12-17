"""The analog mixer: block texture sheet, inventory icon and, with `python tools/textures/mixers.py`, the block models of a plain block and
of the Master block, and their Blockbench source. All original; the user picked the design from rendered proposals
(a panel tilted at 22.5 degrees on a back box, plain cutout sides with a little grain).

Each block holds two voies, seen from the front: voie 1 on the left, voie 2 on the right. The Master block, the rightmost
of a table, swaps voie 2 for the Master section. Behind, inputs sit on steel plates, outputs on copper ones; on each
stereo pair L is east of R, as the socket spots of SocketSpots say."""
from __future__ import annotations

import math
import random

from block_model import Model, flat, img, pack, put, write_model, write_source
from linked_speakers import BLUE, COPPER, COPPER_L, HOLE, ORANGE, RUBBER, STEEL, rubber, socket

RED = (226, 58, 44)
SLOPE = math.tan(math.radians(22.5))
ROT = {"angle": -22.5, "axis": "x", "origin": [8, 2, 0]}
H = 9  # height of the back box
NAME = "analog_mixer"


def plate(i, x0, y0, w, h, copper):
    for y in range(h):
        for x in range(w):
            edge = y in (0, h - 1) or x in (0, w - 1)
            put(i, x0 + x, y0 + y,
                (COPPER_L if y == 0 else COPPER) if copper and edge else STEEL[2] if y == 0 else STEEL[0])


def pair(i, x0, copper):
    """A stereo pair on an 8 px plate: R (blue dot) on the left seen from behind, L (orange dot) on the right."""
    plate(i, x0, 0, 8, 6, copper)
    for dx, dot in ((1, BLUE), (4, ORANGE)):
        socket(i, x0 + dx, 2)
        put(i, x0 + dx + 1, 1, dot)


def back_face(master):
    """Seen from behind, x 0..7 is the right half seen from the front: the Master outputs or voie 2."""
    i = rubber(16, H, 4)
    pair(i, 0, master)
    pair(i, 8, False)
    plate(i, 9, 6, 5, 3, True)  # the Aux output, low under voie 1
    socket(i, 10, 6)
    return i


def top_face(master):
    """Row 0 is the front. A voie strip in each half; the Master half gets a stereo meter instead of the gain trims."""
    i = rubber(16, 16, 5)
    for y in range(16):
        put(i, 7, y, RUBBER[0])
        put(i, 15, y, RUBBER[0])
    for x0 in (3, 11):
        for y in range(1, 7):
            put(i, x0, y, HOLE)
            put(i, x0 + 1, y, HOLE)
    if master:
        for n, y in enumerate(range(9, 16)):
            put(i, 0, y, RED if n < 2 else ORANGE)
            put(i, 1, y, RED if n < 2 else BLUE)
    else:
        put(i, 3, 8, (200, 200, 190))
        put(i, 4, 8, (160, 160, 150))
    put(i, 11, 8, (200, 200, 190))
    put(i, 12, 8, (160, 160, 150))
    return i


def cap(color, w, h):
    f = img(w, h, (*color, 255))
    put(f, 0, 0, tuple(min(255, c + 40) for c in color))
    return f


def cap_sides(color):
    """The sides of a cap: its own colour, darker, lit from the left."""
    shade = lambda f: img(1, 1, (*(int(c * f) for c in color), 255))
    return dict(north=shade(.62), south=shade(.5), east=shade(.5), west=shade(.7))


def knob(m, x, z, color):
    m.cube([x, 3, z], [x + 2, 4, z + 2], flat(color), rotation=ROT, up=cap(color, 2, 2), **cap_sides(color))


def fader(m, x, z, color):
    m.cube([x - 0.5, 3, z], [x + 2.5, 4, z + 1], flat(color), rotation=ROT, up=cap(color, 3, 1), **cap_sides(color))


def front_face():
    """Only the bottom rows: the panel covers the rest."""
    i = rubber(16, H, 3)
    for v in range(H - 2):
        for u in range(16):
            i.putpixel((u, v), (0, 0, 0, 0))
    return i


def side(west):
    """A plain side, transparent above the panel (the cutout layer), with a little grain and a darker bottom row."""
    grain = random.Random(3 if west else 4)
    i = img(16, H)
    for u in range(16):
        z = u + 0.5 if west else 15.5 - u
        for v in range(H):
            y = H - v - 0.5
            if z < 14 and y + 0.5 > 3.08 + SLOPE * (z - 0.5):  # its corner would show above the panel
                continue
            c = RUBBER[0] if y < 1 else RUBBER[2] if grain.random() < 0.12 else RUBBER[1]
            i.putpixel((u, v), (*c, 255))
    return i


def controls(m, master):
    m.cube([0, 2, 0], [16, 3, 16], lambda w, h: rubber(w, h, 3), rotation=ROT, up=top_face(master))
    fader(m, 11, 3, STEEL[3])
    knob(m, 11, 10, STEEL[3])
    knob(m, 11, 13, RED)
    if master:
        fader(m, 3, 3, RED)
    else:
        fader(m, 3, 3, STEEL[3])
        knob(m, 3, 10, STEEL[3])
        knob(m, 3, 13, RED)


def block(master):
    m = Model()
    body = lambda w, h: rubber(w, h, 3)
    # Full width, so that no daylight shows between two mixers side by side.
    m.cube([0, 0, 0], [16, H, 16], body, only=("north", "down", "south"), north=front_face(), south=back_face(master))
    # The sides alone sit a hair inside: flush, they would flicker with the panel's edges.
    m.cube([0.05, 0, 0], [15.95, H, 16], body, only=("east", "west"), east=side(False), west=side(True))
    # A tilted band under the panel's edges fills the steps the sides' pixels leave there.
    m.cube([0.03, 1, 0], [15.97, 2, 16], flat(RUBBER[1]), only=("east", "west"), rotation=ROT)
    # The top of the back wall, from just under the tilted panel's rear edge: any further back leaves a slit.
    m.cube([0, H - 1, 14.4], [16, H, 16], body, only=("up",))
    controls(m, master)
    return m


def sheet():
    return pack([block(False), block(True)], rubber)


CAP_GREY, CAP_RED = (STEEL[4], STEEL[3], STEEL[1]), ((255, 98, 84), RED, (150, 36, 30))  # light, face, shade


def icon_fader(i, x, at, color):
    """A fader of the icon: its slot, and its cap at row {@code at}."""
    for y in range(5, 13):
        put(i, x, y, HOLE)
    light, face, shade = color
    for dx in (-1, 0, 1):
        put(i, x + dx, at, light if dx < 0 else face)
        put(i, x + dx, at + 1, shade)


def icon():
    """The flat inventory icon: two voies and the Master in red, a light above each."""
    i = img(16, 16)
    for y in range(1, 15):
        for x in range(1, 15):
            c = RUBBER[2] if x == 1 or (x * 7 + y * 5) % 11 == 0 else RUBBER[1]
            c = RUBBER[0] if x == 14 or y == 14 else RUBBER[3] if y == 1 else c
            put(i, x, y, c)
    for x, at, color in ((3, 9, CAP_GREY), (7, 6, CAP_GREY), (12, 8, CAP_RED)):
        icon_fader(i, x, at, color)
    put(i, 3, 3, CAP_RED[0])
    put(i, 7, 3, CAP_RED[0])
    put(i, 11, 3, ORANGE)
    put(i, 12, 3, BLUE)
    return i


ITEMS = {NAME: icon}
BLOCKS = {NAME: lambda: sheet()[0]}


def main():
    packed, spots = sheet()
    write_model(NAME, "", block(False), spots)
    write_model(NAME, "_master", block(True), spots)
    write_source(NAME, block(False), spots, {"sheet": packed})
    write_source(f"{NAME}_master", block(True), spots, {"sheet": packed})
    print("wrote the models of", NAME)


if __name__ == "__main__":
    main()
