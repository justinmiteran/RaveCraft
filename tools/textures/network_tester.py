"""The network tester: a hand-held probe with a screen and a copper lead. Imported by gen_textures.py. Original: the
user picked it from rounds of Pillow proposals; the chosen pixels are kept as one palette (gray a-h, copper i-p, screen
q-v, darkest tone first) and a 16x16 grid, one letter per palette index, '.' for transparent."""
from __future__ import annotations

from machine_parts import grid

NETWORK_TESTER = ([
    (20, 20, 24), (30, 30, 36), (40, 42, 49), (54, 56, 64), (70, 72, 82), (88, 91, 101), (110, 113, 123),
    (136, 140, 149),
    (94, 42, 27), (122, 56, 36), (150, 72, 46), (176, 90, 58), (200, 112, 75), (222, 137, 98), (243, 166, 126),
    (255, 198, 164),
    (6, 38, 46), (12, 62, 74), (20, 96, 112), (34, 140, 160), (64, 196, 214), (150, 245, 255)], [
    "............on..",
    "...........dl...",
    "....hhhhhhhg....",
    "...hggggggggc...",
    "...gfqqqqqqec...",
    "...gfqsvssufc...",
    "...ggqvsvsuec...",
    "...gfqsssvufc...",
    "...geuuuuuuec...",
    "...ggefgffeec...",
    "...gfnnffvfec...",
    "...gfllffsfec...",
    "...gfffeeeedc...",
    "...geddddddcb...",
    "....cbbbbbba....",
    "................",
])

ITEMS = {"network_tester": lambda: grid(NETWORK_TESTER)}
