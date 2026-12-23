"""The chain hoist: the motor a line array column hangs from, fixed under the ceiling. Original; the user picked its
shape from rendered proposals. Its chain blocks take the look of Minecraft's own chain, so nothing is drawn for them."""
from __future__ import annotations

import random

import linked_speakers as ls
from block_model import Model, img, pack, put, write_model, write_source
from line_array import links

YELLOW = [(150, 112, 20), (186, 142, 30), (214, 170, 44), (236, 196, 70)]


def plate(w, h, seed=3):
    """The painted front plate, a little worn."""
    r = random.Random(seed)
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, YELLOW[0 if y == h - 1 and x == w - 1 else 1 if y == h - 1 or x == w - 1 else
                                3 if y == 0 or x == 0 else 2 if r.random() < .75 else 1])
    return i


def hoist():
    """The motor, its plate, the bag its chain piles up in, the hook, and the chain down to what hangs below."""
    m = Model()
    m.cube([5.5, 6, 5.5], [10.5, 12, 10.5], ls.rubber)
    m.cube([6.5, 7, 5.1], [9.5, 10, 5.5], plate, only=["north", "east", "west", "up", "down"])
    m.cube([10.5, 5, 6], [13.5, 10, 10], ls.shell)
    m.cube([7, 12, 7], [9, 13, 9], ls.steel, only=["north", "south", "east", "west", "up"])
    m.cube([7.5, 13, 7.5], [8.5, 16, 8.5], ls.steel, only=["north", "south", "east", "west"])
    m.cube([7, 5, 7], [9, 6, 9], ls.steel, only=["north", "south", "east", "west", "down"])
    return links(m, 0, 5)


def hoist_icon():
    """The motor from the front, half again as large so that it fills the icon, on a bit of chain."""
    i = img(16, 16)
    for part, at in ((ls.steel(2, 3), (9, 0)), (ls.steel(4, 1), (8, 3)), (ls.rubber(8, 9), (6, 4)), (plate(4, 4), (8, 7)),
                     (ls.shell(4, 7), (2, 7)), (ls.steel(4, 1), (8, 13)), (ls.steel(2, 2), (9, 14))):
        i.alpha_composite(part, at)
    return i


# --- What gen_textures writes ---
HOIST = "chain_hoist"
BLOCKS = {HOIST: lambda: pack([hoist()], ls.steel)[0]}
ITEMS = {HOIST: hoist_icon}


def write_models():
    """Writes the block model and its Blockbench source."""
    sheet, spots = pack([hoist()], ls.steel)
    write_model(HOIST, "", hoist(), spots)
    write_source(HOIST, hoist(), spots, sheet)
