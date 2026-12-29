"""The hoist remote: a yellow pendant on its cable, with an up and a down button. Imported by gen_textures.py. Original:
the user picked it from Pillow proposals; the chosen pixels are kept as one palette (black a-d, gray e-g, yellow h-m,
darkest tone first) and a 16x16 grid, one letter per palette index, '.' for transparent."""
from __future__ import annotations

from machine_parts import grid

HOIST_REMOTE = ([
    (30, 30, 36), (40, 42, 49), (54, 56, 64), (70, 72, 82),
    (100, 103, 113), (124, 127, 136), (148, 151, 160),
    (112, 78, 16), (146, 104, 22), (182, 136, 32), (206, 160, 44), (226, 184, 62), (242, 208, 98)], [
    ".......cb.......",
    ".......db.......",
    ".....mmlllk.....",
    "....mlklkkki....",
    "....mkbaaaji....",
    "....lbcgfbai....",
    "....lbggfeai....",
    "....laccbbai....",
    "....lkkjkjji....",
    "....lbccbbai....",
    "....kbgffeai....",
    "....kacfebah....",
    "....kjaaaajh....",
    "....jjkjjjih....",
    ".....iiihih.....",
    "................",
])

ITEMS = {"hoist_remote": lambda: grid(HOIST_REMOTE)}
