"""The digital mixer: block texture sheet, inventory icon and, with `python tools/textures/digital_mixer.py`, the block
models of a plain block and of the Master block, and their Blockbench source. All original; the user picked the design
and the icon from rendered proposals (flat faders in front, a screen standing at 45 degrees behind them).

Each block holds two voies, seen from the front: voie 1 on the left, voie 2 on the right, where the Master block, the
rightmost of a table, has the Master section. The screen's meters are painted dark: the game lights the
pixels that carry a real level (ScreenPixels). Behind, the sockets follow the charter of every device and sit where
SocketSpots says: voie 1 and voie 2 or the Master on top, the Aux and the Matrix below."""
from __future__ import annotations

import random

from block_model import Model, flat, img, pack, put, write_model, write_source
from linked_speakers import COPPER, HOLE, RUBBER, SCREEN, SCREEN_EDGE, STEEL, jack, rubber
from mixers import AUX_GREEN, CAP_GREY, CAP_RED, RED, cap, cap_sides, pair

TURQUOISE = (70, 190, 190)  # the Matrix turquoise of the sockets popup
YELLOW = (230, 200, 60)
LIGHT = (200, 204, 210)  # the Master's band
H = 12
DECK = 4  # height and...
DECK_DEPTH = 8  # ...depth of the fader deck; the screen rises behind it
SCREEN_LENGTH = 10.3  # along the slope: it stops under the rim
ROT = {"angle": -45, "axis": "x", "origin": [8, DECK, DECK_DEPTH]}
METER_ROWS = range(3, 10)
NAME = "digital_mixer"


def case(w, h, seed=5):
    """The rubber of the case without its side edges, so that blocks side by side read as one console."""
    grain, i = random.Random(seed), img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, RUBBER[2] if y == 0 or grain.random() < .14 else RUBBER[1])
    for x in range(w):
        put(i, x, h - 1, RUBBER[0])
    return i


def back_face(master):
    """Seen from behind, x 0..7 is the right half seen from the front."""
    i = rubber(16, H, 4)
    pair(i, 1, 2, COPPER if master else None)
    pair(i, 9, 2)
    pair(i, 1, 8, TURQUOISE)
    jack(i, 10, 8, out=AUX_GREEN)
    return i


def front_face():
    """Only the deck's height: the rest is open above the faders."""
    i = case(16, H, 3)
    i.paste(img(16, H - DECK), (0, 0))
    return i


def side(west):
    """A plain side, transparent above the deck and the screen (the cutout layer)."""
    i = case(16, H, 3 if west else 4)
    for u in range(16):
        z = u if west else 15 - u
        for v in range(H - max(DECK, min(H, z - DECK_DEPTH + DECK))):
            i.putpixel((u, v), (0, 0, 0, 0))
    return i


def deck(master):
    """Row 0 is the front. A fader slot per half, and two key lights beside each voie's."""
    i = case(16, DECK_DEPTH, 6)
    for x0 in (2, 10):
        for y in range(1, 7):
            put(i, x0, y, HOLE)
            put(i, x0 + 1, y, HOLE)
    for x in (13,) if master else (5, 13):
        put(i, x, 2, RED)
        put(i, x, 4, YELLOW)
    for y in range(DECK_DEPTH):
        put(i, 8, y, RUBBER[0])
    return i


def dim(color):
    return tuple(int(c * .35) for c in color)


def screen(master):
    """Row 0 is towards the player. No meter is lit: the columns and rows are those of ScreenPixels."""
    i = img(16, 11, (*SCREEN_EDGE, 255))
    i.paste(img(14, 9, (*SCREEN, 255)), (1, 1))
    for x0, band in ((2, LIGHT if master else COPPER), (9, COPPER)):
        for x in range(x0, x0 + 5):
            put(i, x, 1, band)
        for y in METER_ROWS:
            color = dim(RED if y == 9 else YELLOW if y >= 7 else AUX_GREEN)
            put(i, x0, y, color)
            put(i, x0 + 1, y, color)
    return i


def fader(m, x, z, color):
    m.cube([x, DECK, z], [x + 2, DECK + 1, z + 1], flat(color), up=cap(color, 2, 1), **cap_sides(color))


def block(master):
    m = Model()
    # As on the analog mixer: full width, so that no daylight shows between two blocks, with the sides a hair inside.
    m.cube([0, 0, 0], [16, H, 16], case, only=("north", "down", "south"), north=front_face(), south=back_face(master))
    m.cube([0.05, 0, 0], [15.95, H, 16], case, only=("east", "west"), east=side(False), west=side(True))
    m.cube([0, DECK - 1, 0], [16, DECK, DECK_DEPTH], case, only=("up",), up=deck(master))
    m.cube([0, DECK - 1, DECK_DEPTH], [16, DECK, DECK_DEPTH + SCREEN_LENGTH], case, only=("up", "east", "west"),
           rotation=ROT, up=screen(master))
    m.cube([0, H - .75, 15.25], [16, H, 16], flat(RUBBER[2]), only=("up", "north", "east", "west"))
    fader(m, 10, 3 if master else 2, STEEL[4])
    fader(m, 2, 5 if master else 4, RED if master else STEEL[4])
    return m


def sheet():
    return pack([block(False), block(True)], rubber)


def icon():
    """The flat inventory icon, seen from the front: the raised screen and its meters, then the wider fader deck."""
    i = img(16, 16)
    for y in range(2, 9):
        for x in range(2, 14):
            put(i, x, y, RUBBER[3] if y == 2 else RUBBER[0] if x == 13 else RUBBER[1])
    for y in range(3, 9):
        for x in range(3, 13):
            put(i, x, y, SCREEN_EDGE if y == 3 or x == 3 else SCREEN)
    for x, level, band in ((4, 3, COPPER), (7, 4, COPPER), (11, 4, LIGHT)):
        for k in range(level):
            put(i, x, 7 - k, YELLOW if k == 3 else AUX_GREEN)
        put(i, x + 1, 7, band)
    for y in range(9, 14):
        for x in range(1, 15):
            c = RUBBER[2] if (x * 7 + y * 5) % 11 == 0 else RUBBER[1]
            put(i, x, y, RUBBER[3] if y == 9 else RUBBER[0] if y == 13 or x == 14 else c)
    for x, at, (light, face, shade) in ((4, 11, CAP_GREY), (7, 10, CAP_GREY), (11, 10, CAP_RED)):
        for y in range(10, 13):
            put(i, x, y, HOLE)
        for dx in (-1, 0, 1):
            put(i, x + dx, at, light if dx < 0 else face)
            put(i, x + dx, at + 1, shade)
    return i


ITEMS = {NAME: icon}
ENTITY = {"screen_light": lambda: img(16, 16, (255, 255, 255, 255))}  # tinted by ScreenLight, a quad per lit pixel
BLOCKS = {NAME: lambda: sheet()[0]}


def write_models():
    """Writes the block models and their Blockbench sources."""
    packed, spots = sheet()
    write_model(NAME, "", block(False), spots)
    write_model(NAME, "_master", block(True), spots)
    write_source(NAME, block(False), spots, {"sheet": packed})
    write_source(f"{NAME}_master", block(True), spots, {"sheet": packed})
    print("wrote the models of", NAME)


if __name__ == "__main__":
    write_models()
