"""Texture generator: the mod's ORIGINAL 16x16 pixel-art textures, produced by code (Pillow, deterministic).

Usage (from repo root):
    python tools/textures/gen_textures.py                 # write every texture + art/textures/preview.png
    python tools/textures/gen_textures.py --only portable_speaker_fabric

Add a texture: write a function returning a 16x16 RGBA Image, then register it in BLOCKS, ANIMATED
(frames + frametime, writes the .png.mcmeta) or ITEMS. GUI sprites (any size) go in GUI, with their gui
scaling (nine_slice, tile, or none for a plain stretch) written to the .png.mcmeta. A texture retouched by hand (Blockbench, Aseprite...)
must be removed from here, or it will be overwritten.
"""
from __future__ import annotations

import argparse
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

import home_speakers  # sibling module: bookshelf speakers, towers and home subs in each wood
import home_speaker_icons  # sibling module: their inventory icons
import cable_parts  # sibling module: parts of the linked speakers and their cables
import network_tester  # sibling module: the hand-held network tester
import linked_speakers  # sibling module: tops, subs, their grille and the stands
import amplifiers  # sibling module: the compact and touring amps and the passive crossover
import mixers  # sibling module: the analog mixer
import digital_mixer  # sibling module: the digital mixer
import machines  # sibling module: coil winder, its products and the machine screen
import materials  # sibling module: shale family, ores, raw materials

MOD_ID = "ravecraft"
ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / f"src/main/resources/assets/{MOD_ID}"
BLOCK_DIR = ASSETS / "textures/block"
ITEM_DIR = ASSETS / "textures/item"
GUI_DIR = ASSETS / "textures/gui/sprites"
CONTAINER_DIR = ASSETS / "textures/gui/container"
ENTITY_DIR = ASSETS / "textures/entity"
ICON = ASSETS / "icon.png"
PREVIEW = ROOT / "art/textures/preview.png"
S = 16

# --- Palette: keep it small and shared so every texture looks like the same mod.
C = {
    "out": (22, 24, 30),        # outline / deepest shadow
    "case_d": (44, 48, 58),
    "case": (62, 67, 80),
    "case_l": (86, 92, 108),
    "case_h": (118, 125, 142),  # bevel highlight
    "rivet": (140, 148, 166),
    "accent_d": (20, 110, 130),
    "accent": (40, 200, 220),
    "accent_l": (150, 245, 255),
    "white": (235, 250, 255),
}


def rgba(c, a=255):
    return (*c, a)


def new(fill=None):
    return Image.new("RGBA", (S, S), rgba(fill) if fill else (0, 0, 0, 0))


def px(img, x, y, c, a=255):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), rgba(c, a))


def rect(img, x0, y0, x1, y1, c):
    ImageDraw.Draw(img).rectangle([x0, y0, x1, y1], fill=rgba(c))


def grain(img, seed, amount=1):
    """Subtle per-pixel value jitter, vanilla-style (no smooth gradients)."""
    rnd = random.Random(seed)
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            if a == 0:
                continue
            d = rnd.choice((-6, 0, 0, 0, 5)) * amount
            img.putpixel((x, y), (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a))


def casing(seed):
    """Bevelled metal panel with corner rivets, lit from the top-left."""
    img = new(C["case"])
    grain(img, seed)
    for i in range(S):
        px(img, i, 0, C["out"]); px(img, i, S - 1, C["out"])
        px(img, 0, i, C["out"]); px(img, S - 1, i, C["out"])
    for i in range(1, S - 1):
        px(img, i, 1, C["case_h"]); px(img, 1, i, C["case_h"])
        px(img, i, S - 2, C["case_d"]); px(img, S - 2, i, C["case_d"])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px(img, x, y, C["rivet"]); px(img, x + 1, y + 1, C["case_d"])
    return img


def inset(img, x0, y0, x1, y1, fill):
    """Recessed window: dark top/left lip, light bottom/right lip."""
    rect(img, x0, y0, x1, y1, fill)
    for x in range(x0, x1 + 1):
        px(img, x, y0 - 1, C["case_d"]); px(img, x, y1 + 1, C["case_l"])
    for y in range(y0, y1 + 1):
        px(img, x0 - 1, y, C["case_d"]); px(img, x1 + 1, y, C["case_l"])


# ---------------------------------------------------------------- textures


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
ANIMATED = {}  # name -> (frames fn, frametime ticks)
ITEMS = {  # name -> fn (flat item textures)
    "portable_speaker": portable_speaker,
    "portable_speaker_overlay": portable_speaker_overlay,
    "portable_speaker_overlay_on": portable_speaker_overlay_on,
    "party_speaker": party_speaker,
    "party_speaker_overlay": party_speaker_overlay,
    "party_speaker_overlay_on": party_speaker_overlay_on,
}
BLOCKS.update(materials.BLOCKS)
ITEMS.update(materials.ITEMS)
BLOCKS.update(machines.BLOCKS)
ANIMATED.update(machines.ANIMATED)
ITEMS.update(machines.ITEMS)
ITEMS.update(cable_parts.ITEMS)
ITEMS.update(network_tester.ITEMS)
ITEMS.update(linked_speakers.ITEMS)
BLOCKS.update(linked_speakers.BLOCKS)
ANIMATED.update(linked_speakers.ANIMATED)
BLOCKS.update(amplifiers.BLOCKS)
ANIMATED.update(amplifiers.ANIMATED)
ITEMS.update(amplifiers.ITEMS)
BLOCKS.update(mixers.BLOCKS)
ITEMS.update(mixers.ITEMS)
BLOCKS.update(digital_mixer.BLOCKS)
ITEMS.update(digital_mixer.ITEMS)
BLOCKS.update(home_speakers.BLOCKS)
ANIMATED.update(home_speakers.ANIMATED)
ITEMS.update(home_speaker_icons.ITEMS)


# ---------------------------------------------------------------- GUI sprites (speaker screen)
# A vanilla-style container window (light grey, black outline with cut corners, white/dark bevels), recessed
# panels, the speaker fabric tinted at draw time, a copper progress bar and 9x9 icons with a drop shadow.
GUI_GREY, GUI_LIGHT, GUI_DARK, GUI_INK = (198, 198, 198), (255, 255, 255), (85, 85, 85), (0, 0, 0)
PANEL, PANEL_TL, PANEL_BR = (139, 139, 139), (55, 55, 55), (255, 255, 255)
ICON_SHADOW = (40, 40, 40)
COPPER_D = (166, 92, 46)
CYAN = (64, 214, 232)
OFF_GREY = (176, 176, 176)
WHITE, WHITE_D = (240, 240, 240), (190, 190, 190)
PLAY_INK = (58, 30, 14)


def gui_window():
    """16x16, nine_slice border 4: outline with cut corners, 2 px light bevel top-left, 2 px dark bevel bottom-right."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if x in (0, 15) and y in (0, 15):
                continue
            if x in (0, 15) or y in (0, 15) or (x in (1, 14) and y in (1, 14)):
                px(img, x, y, GUI_INK)
                continue
            lt, rb = min(x - 1, y - 1), min(14 - x, 14 - y)
            if lt < 2 and lt < rb:
                px(img, x, y, GUI_LIGHT)
            elif rb < 2 and rb < lt:
                px(img, x, y, GUI_DARK)
            else:
                px(img, x, y, GUI_GREY)
    return img


def gui_inset():
    """16x16, nine_slice border 1: a recessed panel like an inventory slot (dark top-left lip, white bottom-right)."""
    img = Image.new("RGBA", (16, 16), rgba(PANEL))
    for i in range(15):
        px(img, i, 0, PANEL_TL); px(img, 0, i, PANEL_TL)
        px(img, i + 1, 15, PANEL_BR); px(img, 15, i + 1, PANEL_BR)
    return img


def gui_fabric():
    """The block's fabric weave, tiled and tinted with the speaker's colour at draw time."""
    return portable_speaker_fabric()


def gui_progress_track():
    """16x5, nine_slice border 2: a dark groove, shadowed on top."""
    img = Image.new("RGBA", (16, 5), (0, 0, 0, 0))
    for y in range(5):
        for x in range(16):
            if x in (0, 15) and y in (0, 4):
                continue
            edge = x in (0, 15) or y in (0, 4)
            px(img, x, y, (12, 12, 14) if edge else (24, 24, 28) if y == 1 else (44, 44, 50))
    return img


def gui_progress_fill():
    """16x3, nine_slice border 1: copper with a highlight on top and a darker bottom row."""
    img = Image.new("RGBA", (16, 3), (0, 0, 0, 0))
    for x in range(16):
        px(img, x, 0, COPPER_L); px(img, x, 1, COPPER); px(img, x, 2, COPPER_D)
    return img


def gui_progress_knob():
    """5x9 handle: outline with cut corners, white highlight top-left, grey shadow bottom-right."""
    img = Image.new("RGBA", (5, 9), (0, 0, 0, 0))
    for y in range(9):
        for x in range(5):
            if x in (0, 4) and y in (0, 8):
                continue
            if x in (0, 4) or y in (0, 8):
                px(img, x, y, GUI_INK)
            elif x == 1 or y == 1:
                px(img, x, y, GUI_LIGHT)
            elif x == 3 or y == 7:
                px(img, x, y, (120, 120, 120))
            else:
                px(img, x, y, (212, 212, 212))
    return img


# 9x9 icons: a glyph of at most 8x8, centred in the top-left 8x8, with a 1 px drop shadow down-right.
# Each glyph maps its characters to colours ('.' is empty).
SHUFFLE = ["......#",
           "#...###",
           ".#.#..#",
           "..#....",
           ".#.#..#",
           "#...###",
           "......#"]
REPEAT = [".....#..",
          "#######.",
          "#....#.#",
          "#......#",
          "#.#....#",
          ".#######",
          "..#....."]
POWER = ["...#...",
         ".#.#.#.",
         "#..#..#",
         "#.....#",
         "#.....#",
         ".#...#.",
         "..###.."]
# Mono: one disc; stereo: the same disc split into the left (orange) and right (blue) outputs' colours.
DISC = ["..###..",
        ".#####.",
        "#######",
        "#######",
        "#######",
        ".#####.",
        "..###.."]
SPLIT_DISC = ["..o..b..",
              ".oo..bb.",
              "ooo..bbb",
              "ooo..bbb",
              "ooo..bbb",
              ".oo..bb.",
              "..o..b.."]
PEER_INK = {"#": (226, 226, 230), "+": (250, 250, 252), "d": (150, 150, 158)}
ICON_GLYPHS = {
    "shuffle": (SHUFFLE, {"#": OFF_GREY}),
    "shuffle_on": (SHUFFLE, {"#": CYAN}),
    "previous": (["#...#",
                  "#..##",
                  "#.###",
                  "#####",
                  "#.###",
                  "#..##",
                  "#...#"], {"#": WHITE}),
    "play": (["#...",
              "##..",
              "###.",
              "####",
              "###.",
              "##..",
              "#..."], {"#": PLAY_INK}),
    "pause": (["##.##"] * 7, {"#": PLAY_INK}),
    "next": (["#...#",
              "##..#",
              "###.#",
              "#####",
              "###.#",
              "##..#",
              "#...#"], {"#": WHITE}),
    "repeat_off": (REPEAT, {"#": OFF_GREY}),
    "repeat_all": (REPEAT, {"#": CYAN}),
    "repeat_one": ([".....#..",
                    "#######.",
                    "#...w#.#",
                    "#..ww..#",
                    "#.#.w..#",
                    ".#######",
                    "..#....."], {"#": CYAN, "w": WHITE}),
    "volume": (["...#..#.",
                "..##...#",
                "####.#.#",
                "####.#.#",
                "####.#.#",
                "..##...#",
                "...#..#."], {"#": (64, 64, 64)}),
    "view_tree": (["###.....",
                   "#.......",
                   "#.#####.",
                   "#.......",
                   "#.#####.",
                   "#.......",
                   "#.#####."], {"#": WHITE}),
    "view_list": (["#.######",
                   "........",
                   "#.######",
                   "........",
                   "#.######",
                   "........",
                   "#.######"], {"#": WHITE}),
    "refresh": (["..###.#.",
                 ".#...##.",
                 "#...###.",
                 "#.......",
                 "#......#",
                 ".#....#.",
                 "..####.."], {"#": WHITE}),
    "layout_mono": (DISC, {"#": WHITE}),
    "layout_stereo": (SPLIT_DISC, {"o": (240, 160, 48), "b": (90, 169, 240)}),
    "power_on": (POWER, {"#": (96, 236, 120)}),
    "power_off": (POWER, {"#": OFF_GREY}),
    "plus": (["..##..",
              "..##..",
              "######",
              "######",
              "..##..",
              "..##.."], {"#": (96, 224, 96)}),
    "remove": (["##..##",
                ".####.",
                "..##..",
                "..##..",
                ".####.",
                "##..##"], {"#": (232, 72, 72)}),
    "excluded": (["..###..",
                  ".#...#.",
                  "#...#.#",
                  "#..#..#",
                  "#.#...#",
                  ".#...#.",
                  "..###.."], {"#": (232, 72, 72)}),
    "exclude": (["..###..",
                 ".#...#.",
                 "#...#.#",
                 "#..#..#",
                 "#.#...#",
                 ".#...#.",
                 "..###.."], {"#": OFF_GREY}),
    "folder": (["+++.....",
                "dddddddd",
                "d++++++d",
                "d######d",
                "d######d",
                "d######d",
                "dddddddd"], {"#": (232, 190, 80), "+": (252, 226, 140), "d": (170, 120, 36)}),
    "playlist": (["######..",
                  "........",
                  "######..",
                  "......##",
                  "####..#.",
                  "......#.",
                  "....###."], {"#": (150, 206, 255)}),
    "track": (["..##..",
               "..#+#.",
               "..#..#",
               "..#...",
               "..#...",
               "###...",
               "###..."], {"#": WHITE, "+": WHITE_D}),
    "pc": (["oooooooo",
            "o++###.o",
            "o+####.o",
            "o######o",
            "oooooooo",
            "...oo...",
            ".oooooo."], {"o": (210, 210, 214), "#": (40, 150, 190), "+": (130, 230, 250)}),
    "usb": ([".www.",
             ".w.w.",
             ".www.",
             "#####",
             "#+++#",
             "#+dd#",
             "#+dd#",
             "#####"], {"w": (200, 200, 206), "#": (30, 60, 120), "+": (90, 140, 220), "d": (50, 96, 180)}),
    "stream": ([".#...#.",
                "#..+..#",
                "#.+++.#",
                "#..+..#",
                ".#.+.#.",
                "...+...",
                "..+++.."], {"#": (150, 206, 255), "+": WHITE}),
    "lock": ([".ssss.",
              "s....s",
              "s....s",
              "######",
              "##dd##",
              "###d##",
              "######"], {"s": (176, 176, 184), "#": (226, 186, 70), "d": (110, 80, 20)}),
    # The sockets popup: what sits at the far end of a cable, and the warning mark.
    "peer_player": (["+#######",
                     "#dd#dd#d",
                     "########",
                     "........",
                     "..####..",
                     "..#dd#..",
                     "..####.."], PEER_INK),
    "peer_amp": (["+#######",
                  "#d#d#d#d",
                  "########",
                  "#dd##dd#",
                  "#dd##dd#",
                  "########"], PEER_INK),
    "peer_mixer": (["......+#",
                    "....+#d#",
                    "..+#d#d#",
                    "+#d#d#d#",
                    "########",
                    "#dd##dd#"], PEER_INK),
    "peer_top": (["+#####",
                  "#.dd.d",
                  "#d..dd",
                  "#.dd.d",
                  "#.dd.d",
                  "#d..dd",
                  "#.dd.d",
                  "#####d"], PEER_INK),
    "peer_sub": (["+######",
                  "#.ddd.d",
                  "#d...dd",
                  "#d.#.dd",
                  "#d...dd",
                  "#.ddd.d",
                  "######d"], PEER_INK),
    "peer_home": (["+####",
                   "#.d.d",
                   "#d#dd",
                   "#.d.d",
                   "#####",
                   "#.d.d",
                   "#d#dd",
                   "#.d.d"], PEER_INK),
    "warning": (["...+...",
                 "..+#d..",
                 "..#k#..",
                 ".##k##.",
                 ".#####.",
                 "###k##d",
                 "ddddddd"], {"#": (255, 176, 80), "+": (255, 214, 150), "d": (196, 116, 40), "k": (90, 50, 10)}),
    "sockets": ([".+###d..",
                 ".#kkkd..",
                 ".#kOkd..",
                 ".#kkkd..",
                 ".ddddd..",
                 "...O....",
                 "...OOOO.",
                 "......O."], {"+": (250, 250, 252), "#": (226, 226, 230), "d": (110, 110, 118),
                               "k": (30, 30, 34), "O": (240, 160, 48)}),
}


def gui_icon(name):
    rows, palette = ICON_GLYPHS[name]
    h, w = len(rows), max(len(r) for r in rows)
    x0, y0 = (8 - w) // 2, (8 - h) // 2
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    cells = [(x, y, palette[ch]) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch in palette]
    filled = {(x, y) for x, y, _ in cells}
    for x, y, _ in cells:
        if (x + 1, y + 1) not in filled:
            px(img, x0 + x + 1, y0 + y + 1, ICON_SHADOW)
    for x, y, c in cells:
        px(img, x0 + x, y0 + y, c)
    return img


LED = [".ooo.",
       "o+##o",
       "o###o",
       "o##do",
       ".ooo."]


def gui_led(on):
    main, light, dark = (LED_ON, (200, 255, 210), (60, 190, 90)) if on else (LED_OFF, (90, 50, 50), (40, 20, 20))
    colours = {"o": (16, 16, 18), "#": main, "+": light, "d": dark}
    img = Image.new("RGBA", (5, 5), (0, 0, 0, 0))
    for y, row in enumerate(LED):
        for x, ch in enumerate(row):
            if ch in colours:
                px(img, x, y, colours[ch])
    return img


def nine_slice(w, h, border):
    return {"type": "nine_slice", "width": w, "height": h, "border": border}


GUI = {  # sprite path under textures/gui/sprites -> (fn, gui scaling or None)
    "speaker/window": (gui_window, nine_slice(16, 16, 4)),
    "speaker/inset": (gui_inset, nine_slice(16, 16, 1)),
    "speaker/fabric": (gui_fabric, {"type": "tile", "width": 16, "height": 16}),
    "speaker/progress_track": (gui_progress_track, nine_slice(16, 5, 2)),
    "speaker/progress_fill": (gui_progress_fill, nine_slice(16, 3, 1)),
    "speaker/progress_knob": (gui_progress_knob, None),
    # The amplifier's faders: the player's progress bar stood upright (transposed, so the light stays top-left).
    "amplifier/fader_track": (lambda: gui_progress_track().transpose(Image.Transpose.TRANSPOSE), nine_slice(5, 16, 2)),
    "amplifier/fader_fill": (lambda: gui_progress_fill().transpose(Image.Transpose.TRANSPOSE), nine_slice(3, 16, 1)),
    "amplifier/fader_knob": (lambda: gui_progress_knob().transpose(Image.Transpose.TRANSPOSE), None),
    **{f"speaker/{n}": ((lambda n=n: gui_icon(n)), None) for n in ICON_GLYPHS},
    "speaker/led_on": (lambda: gui_led(True), None),
    "speaker/led_off": (lambda: gui_led(False), None),
    **machines.GUI,
}


def save_gui(name, img, scaling):
    path = GUI_DIR / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    meta = path.with_name(path.name + ".mcmeta")
    if scaling:
        meta.write_text(json.dumps({"gui": {"scaling": scaling}}, indent=2) + "\n", encoding="utf-8")
    elif meta.exists():
        meta.unlink()


def save_animated(name, frames, frametime):
    n = frames[0].width  # 16, or more for a large model face
    strip = Image.new("RGBA", (n, n * len(frames)))
    for i, f in enumerate(frames):
        strip.paste(f, (0, n * i))
    strip.save(BLOCK_DIR / f"{name}.png")
    (BLOCK_DIR / f"{name}.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": frametime}}, indent=2) + "\n", encoding="utf-8")
    return frames[0]


def preview_sheet(tiles, scale=8, cols=5):
    pad = 4
    rows = (len(tiles) + cols - 1) // cols
    cell = S * scale + pad
    sheet = Image.new("RGBA", (cols * cell + pad, rows * cell + pad), (40, 40, 40, 255))
    for i, (_, img) in enumerate(tiles):
        x, y = pad + (i % cols) * cell, pad + (i // cols) * cell
        big = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
        sheet.paste(big, (x, y), big)
    return sheet


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", help="generate a single texture by name")
    args = ap.parse_args()
    BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    ITEM_DIR.mkdir(parents=True, exist_ok=True)
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)

    tiles = []
    for name, fn in BLOCKS.items():
        if args.only and args.only != name:
            continue
        img = fn(); img.save(BLOCK_DIR / f"{name}.png"); tiles.append((name, img))
    for name, (fn, ft) in ANIMATED.items():
        if args.only and args.only != name:
            continue
        frames = fn()
        save_animated(name, frames, ft)
        tiles += [(f"{name}#{i}", f) for i, f in enumerate(frames[:3])]
    for name, fn in ITEMS.items():
        if args.only and args.only != name:
            continue
        img = fn(); img.save(ITEM_DIR / f"{name}.png"); tiles.append((name, img))
    for name, (fn, scaling) in GUI.items():
        if args.only and args.only != name:
            continue
        img = fn(); save_gui(name, img, scaling); tiles.append((name, img))
    for name, fn in (linked_speakers.ENTITY | digital_mixer.ENTITY).items():
        if args.only and args.only != name:
            continue
        ENTITY_DIR.mkdir(parents=True, exist_ok=True)
        img = fn(); img.save(ENTITY_DIR / f"{name}.png"); tiles.append((name, img))
    for name, fn in machines.CONTAINERS.items():
        if args.only and args.only != name:
            continue
        CONTAINER_DIR.mkdir(parents=True, exist_ok=True)
        fn().save(CONTAINER_DIR / f"{name}.png")
        print("wrote container", name)

    if not args.only:
        # Mod icon (mod menu): the logo, scaled up without smoothing.
        logo().resize((128, 128), Image.NEAREST).save(ICON)
    if tiles:
        preview_sheet(tiles).save(PREVIEW)
    for name, _ in tiles:
        print("wrote", name)
    print("preview:", PREVIEW.relative_to(ROOT))


if __name__ == "__main__":
    main()
