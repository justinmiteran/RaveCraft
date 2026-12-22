"""The portable and party speakers (block faces and inventory icons) and the mod logo."""
from __future__ import annotations

import math
import random

from PIL import Image, ImageDraw

from pixels import C, S, new, px, rect

# Portable speaker (barrel shape, models/block/portable_speaker.json). The fabric is a light grey weave tinted in
# game by the dye colour (tintindex 0), so it stays bright and low-contrast; rubber, radiator and the copper logo
# are never tinted. The details texture is a transparent overlay (cutout): equaliser logo at
# (0,0)-(8,5), top controls row at v=8 (front edge of the top, the handle posts cover v=9-10).
RUBBER = [(26, 27, 32), (38, 40, 47), (52, 55, 64), (72, 76, 88)]
COPPER, COPPER_L = (214, 132, 72), (240, 172, 112)
LED_OFF, LED_ON = (60, 30, 30), (110, 255, 140)
EQ_LOGO = ["....#...",
           "..#.#...",
           "..#.#.#.",
           "#.#.#.#.",
           "........"]


def portable_speaker_fabric():
    rnd = random.Random(11)
    img = new()
    for y in range(S):
        for x in range(S):
            v = 236 if (x + y) % 2 else 206
            if (x + 2 * y) % 7 == 0:
                v -= 16
            v += rnd.randint(-6, 6)
            px(img, x, y, (v, v, v))
    return img


def portable_speaker_rubber():
    rnd = random.Random(5)
    img = new()
    for y in range(S):
        for x in range(S):
            px(img, x, y, RUBBER[1] if rnd.random() > 0.18 else RUBBER[2])
    return img


def portable_speaker_radiator():
    """End cap: rubber rim and a recessed passive radiator centred on (8, 8)."""
    img = portable_speaker_rubber()
    for y in range(S):
        for x in range(S):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if 3.1 < d <= 3.9:
                px(img, x, y, RUBBER[3] if x + y < 15 else RUBBER[0])
            elif 2.0 < d <= 3.1:
                px(img, x, y, (16, 17, 21))
            elif d <= 2.0:
                px(img, x, y, RUBBER[2] if x + y < 15 else RUBBER[1])
    px(img, 7, 7, RUBBER[3])
    return img


def speaker_details(on):
    img = new()
    for y, row in enumerate(EQ_LOGO):
        for x, ch in enumerate(row):
            if ch == "#":
                px(img, x, y, COPPER_L if y == 0 or EQ_LOGO[y - 1][x] != "#" else COPPER)
    led = LED_ON if on else LED_OFF
    # Top controls along the front edge (v=8), clear of the handle posts.
    px(img, 2, 8, RUBBER[3])                 # volume down
    px(img, 4, 8, COPPER)                    # play
    px(img, 6, 8, RUBBER[3])                 # volume up
    px(img, 7, 8, led)                       # power LED
    return img


def portable_speaker_details():
    return speaker_details(False)


def portable_speaker_top(on=False):
    """The top controls on their own texture, the only face that changes when the speaker is on."""
    return face_of(speaker_details(on), (0, 8, 8, 12))


def portable_speaker_top_on():
    return portable_speaker_top(True)


def face_of(sheet, box):
    """The `box` of a sheet moved to the top-left corner of its own texture."""
    img = new()
    img.paste(sheet.crop(box), (0, 0))
    return img


# Inventory icon (flat, GUI only, boombox front with radiator end caps): layer 0 is the grey fabric, tinted with the dye colour like leather armour;
# the overlay holds what is never tinted (outline, rubber, copper logo, controls).
SPEAKER_ICON = ["................",
                "....oooooooo....",
                "...ohhhhhhhho...",
                "...orrrrrrrro...",
                "...or......ro...",
                ".ooTTTTTTTTgToo.",
                "orrffffffffffhro",
                "rrrffffCCffffrrR",
                "rkrffffccffffrkR",
                "rkrfCCfccffffrkR",
                "rkrfccfccfCCfrkR",
                "rrrfccfccfccfrrR",
                "orrFFFFFFFFFFrro",
                ".ooDDDDDDDDDDoo.",
                "...oooooooooo...",
                "................"]
ICON_FABRIC = {"T": 205, "f": 175, "F": 135, "D": 105}
ICON_DETAILS = {"o": (14, 14, 18), "r": RUBBER[1], "R": RUBBER[0], "h": RUBBER[3], "k": (16, 17, 21),
                "c": COPPER, "C": COPPER_L, "g": LED_OFF}


def speaker_icon_layer(fabric, on=False):
    img = new()
    for y, row in enumerate(SPEAKER_ICON):
        for x, ch in enumerate(row):
            if fabric and ch in ICON_FABRIC:
                v = ICON_FABRIC[ch]
                px(img, x, y, (v, v, v))
            elif not fabric and ch in ICON_DETAILS:
                px(img, x, y, LED_ON if on and ch == "g" else ICON_DETAILS[ch])
    return img


def portable_speaker():
    return speaker_icon_layer(True)


def portable_speaker_overlay():
    return speaker_icon_layer(False)


def portable_speaker_overlay_on():
    return speaker_icon_layer(False, on=True)


# Party speaker (upright box, models/block/party_speaker.json, look v3). Only the woven grille is tinted
# (tintindex 0): a period-2 checker of light and dark threads with random variation, a lit top-left edge and a
# shaded right edge, as on the v3 proposal. The front face maps u 2..14, v 0..16, and the plinth below it has
# its own strip (columns 0-1, turned 90°) that carries the weave on and ends in a shaded bottom edge. Body sides, top and
# bottom use the portable's rubber. The panel texture is a cutout overlay atlas, never tinted: equaliser logo at
# (0,0)-(8,5) for the front, the side control panel at (0,8)-(10,13) (volume -, play, volume +, LED), and an opaque
# 3x3 corner bumper tile at (13,0)-(16,3).
PANEL_SLOT = (0x18, 0x19, 0x1E)  # side panel strip and its key colours, from the v3 proposal
PANEL_KEY = (0x4E, 0x53, 0x5F)
PANEL_LEDGE = (0x2C, 0x2F, 0x37)
GRILLE_LIGHT = (229, 202)  # threads on even (x + y), mostly the first
GRILLE_DARK = (179, 152, 126)  # threads on odd (x + y), mostly the first, rarely the last
GRILLE_EDGE = (240, 152)  # top-left and right borders of the face


def party_grille_thread(rnd, x, y):
    if (x + y) % 2 == 0:
        return GRILLE_LIGHT[0] if rnd.random() < 0.7 else GRILLE_LIGHT[1]
    roll = rnd.random()
    return GRILLE_DARK[0] if roll < 0.6 else GRILLE_DARK[1] if roll < 0.97 else GRILLE_DARK[2]


def party_speaker_grille():
    rnd = random.Random(23)
    img = new()
    for y in range(S):
        for x in range(S):
            v = party_grille_thread(rnd, x, y)
            if x == 2 or y == 0:
                v = GRILLE_EDGE[0]
            elif x == 13:
                v = GRILLE_EDGE[1]
            px(img, x, y, (v, v, v))
    # Plinth strip (body_lower's front, uv 0..2 x 2..14, turned 90°: column 0 is its top row, column 1 its bottom
    # row, and v 2..14 runs right to left): one row of weave, in step with the face's checker above it, over a plain
    # shaded bottom edge.
    for i in range(2, 14):
        px(img, 0, i, (party_grille_thread(rnd, 1, i),) * 3)
        px(img, 1, i, (GRILLE_EDGE[1],) * 3)
    return img


def party_speaker_rubber():
    return portable_speaker_rubber()


def party_panel(on):
    img = new()
    for y, row in enumerate(EQ_LOGO):
        for x, ch in enumerate(row):
            if ch == "#":
                px(img, x, y, COPPER_L if y == 0 or EQ_LOGO[y - 1][x] != "#" else COPPER)
    # Corner bumper: lighter rubber, lit from the top-left.
    rect(img, 13, 0, 15, 2, RUBBER[2])
    for i in range(3):
        px(img, 13 + i, 0, RUBBER[3]); px(img, 13, i, RUBBER[3]); px(img, 15, i, RUBBER[1])
    px(img, 15, 0, RUBBER[2]); px(img, 14, 2, RUBBER[1])
    # Side control panel, as on the v3 proposal: a recessed dark strip holding volume -, play, volume + and the
    # power LED, over a lighter ledge. Rows 8 and 12 stay clear so the body rubber shows around the panel.
    rect(img, 1, 9, 8, 10, PANEL_SLOT)
    rect(img, 1, 11, 8, 11, PANEL_LEDGE)
    px(img, 2, 10, PANEL_KEY); px(img, 6, 10, PANEL_KEY)                   # volume down, volume up
    px(img, 4, 9, COPPER_L); px(img, 4, 10, COPPER)                        # play
    px(img, 8, 10, LED_ON if on else LED_OFF)                               # power LED
    return img


def party_speaker_panel():
    return party_panel(False)


def party_speaker_side(on=False):
    """The side control panel on its own texture, the only face that changes when the speaker is on."""
    return face_of(party_panel(on), (0, 8, 10, 13))


def party_speaker_side_on():
    return party_speaker_side(True)


def party_icon_layer(grille, on=False):
    """Inventory icon, front view: grille layer (tinted) or overlay (outline, corners, logo, LED)."""
    img = new()
    for y in range(1, 15):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (1, 14)
            if grille and not edge:
                v = 175 if (x + y) % 2 == 0 else 135
                v = 200 if y == 2 or x == 4 else 105 if y == 13 or x == 11 else v
                px(img, x, y, (v, v, v))
            elif not grille and edge:
                px(img, x, y, (14, 14, 18))
    if grille:
        return img
    for cx, cy in ((2, 0), (11, 0), (2, 13), (11, 13)):
        rect(img, cx, cy, cx + 2, cy + 2, RUBBER[2])
        px(img, cx, cy, RUBBER[3]); px(img, cx + 2, cy + 2, RUBBER[1])
    for x, top in ((5, 5), (7, 3), (9, 4)):  # equaliser logo, top-left of the grille
        for y in range(top, 7):
            px(img, x, y, COPPER_L if y == top else COPPER)
    px(img, 9, 14, LED_ON if on else LED_OFF)
    return img


def party_speaker():
    return party_icon_layer(True)


def party_speaker_overlay():
    return party_icon_layer(False)


def party_speaker_overlay_on():
    return party_icon_layer(False, on=True)


# Mod logo (mod menu icon): the equaliser logo of the speakers at twice its size, its bars one
# pixel apart, on the portable speaker's black fabric framed in rubber.
LOGO_FABRIC = (40, 41, 46)
LOGO_FABRIC_FULL = 200  # fabric value drawn as LOGO_FABRIC
LOGO_X, LOGO_Y = 2, 4
LOGO_SHADOW = (14, 14, 18)
LOGO_COPPER = [(138, 74, 38), (176, 100, 52), COPPER, COPPER_L, (252, 206, 158)]  # darkest to lightest


def logo_background():
    img = portable_speaker_fabric()
    for y in range(S):
        for x in range(S):
            v = img.getpixel((x, y))[0]
            px(img, x, y, tuple(int(c * v / LOGO_FABRIC_FULL) for c in LOGO_FABRIC))
    for i in range(S):
        px(img, i, 0, RUBBER[3]); px(img, 0, i, RUBBER[3])
        px(img, i, S - 1, RUBBER[0]); px(img, S - 1, i, RUBBER[0])
    for i in range(1, S - 1):
        for x, y in ((i, 1), (1, i), (i, S - 2), (S - 2, i)):
            px(img, x, y, RUBBER[1])
    for x in (0, S - 1):
        for y in (0, S - 1):
            img.putpixel((x, y), (0, 0, 0, 0))
    return img


def logo():
    img = logo_background()
    # EQ_LOGO has its bars on even columns: each becomes 2 px wide, 3 px from the next.
    cells = [(LOGO_X + x // 2 * 3, y) for y, row in enumerate(EQ_LOGO) for x, ch in enumerate(row) if ch == "#"]
    for x, y in cells:
        top = LOGO_Y + 2 * y
        rect(img, x + 1, top + 1, x + 2, top + 2, LOGO_SHADOW)
    dark, mid, copper, light, shine = LOGO_COPPER
    for x, y in cells:
        top = LOGO_Y + 2 * y
        first, last = (x, y - 1) not in cells, (x, y + 1) not in cells
        px(img, x, top, shine if first else light); px(img, x + 1, top, light if first else copper)
        px(img, x, top + 1, copper if last or y % 2 == 0 else light); px(img, x + 1, top + 1, dark if last else mid)
    return img


BLOCKS = {
    "portable_speaker_radiator": portable_speaker_radiator,
    "portable_speaker_fabric": portable_speaker_fabric,
    "portable_speaker_rubber": portable_speaker_rubber,
    "portable_speaker_details": portable_speaker_details,
    "portable_speaker_top": portable_speaker_top,
    "portable_speaker_top_on": portable_speaker_top_on,
    "party_speaker_grille": party_speaker_grille,
    "party_speaker_rubber": party_speaker_rubber,
    "party_speaker_panel": party_speaker_panel,
    "party_speaker_side": party_speaker_side,
    "party_speaker_side_on": party_speaker_side_on,
}

ITEMS = {  # name -> fn (flat item textures)
    "portable_speaker": portable_speaker,
    "portable_speaker_overlay": portable_speaker_overlay,
    "portable_speaker_overlay_on": portable_speaker_overlay_on,
    "party_speaker": party_speaker,
    "party_speaker_overlay": party_speaker_overlay,
    "party_speaker_overlay_on": party_speaker_overlay_on,
}
