"""GUI sprites shared by the mod's screens: window, insets, progress bar, faders, 9x9 icons and LEDs."""
from __future__ import annotations

from PIL import Image

from pixels import inset, new, px, rgba
from portable_speakers import COPPER, COPPER_L, LED_OFF, LED_ON, portable_speaker_fabric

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
    "peer_processor": (["+#######",
                        "#d.d.d.d",
                        "#d.d.d.d",
                        "########",
                        "#dddddd#",
                        "########"], PEER_INK),
    "peer_splitter": (["...+...",
                       "...#...",
                       "+######",
                       "#.#.#.#",
                       "#.#.#.#",
                       "d.d.d.d"], PEER_INK),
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


# The mixer screens' knob, seen from above: a 9x9 grey cap lit from the top left. The ring of dots and the pointer
# around and over it follow the value, so the screen draws them.
KNOB_HIGH, KNOB_MID, KNOB_DARK = (232, 232, 236), (198, 198, 204), (150, 150, 158)
KNOB_CAP = ("..hhhhh..", ".hhhhhmm.", "hhhmmmmmd", "hhmmmmmmd", "hmmmmmmmd", "hmmmmmmdd",
            "hmmmmmddd", ".mmdddddd", "..ddddd..")


def gui_mixer_knob():
    """9x9 knob cap: light top left, dark bottom right, cut corners."""
    img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    tones = {"h": KNOB_HIGH, "m": KNOB_MID, "d": KNOB_DARK}
    for y, row in enumerate(KNOB_CAP):
        for x, ch in enumerate(row):
            if ch in tones:
                px(img, x, y, tones[ch])
    return img


def nine_slice(w, h, border):
    return {"type": "nine_slice", "width": w, "height": h, "border": border}


GUI = {  # sprite path under textures/gui/sprites -> (fn, gui scaling or None)
    "widget/window": (gui_window, nine_slice(16, 16, 4)),
    "widget/inset": (gui_inset, nine_slice(16, 16, 1)),
    "widget/fabric": (gui_fabric, {"type": "tile", "width": 16, "height": 16}),
    "widget/progress_track": (gui_progress_track, nine_slice(16, 5, 2)),
    "widget/progress_fill": (gui_progress_fill, nine_slice(16, 3, 1)),
    "widget/progress_knob": (gui_progress_knob, None),
    # The amplifier's faders: the player's progress bar stood upright (transposed, so the light stays top-left).
    "widget/fader_track": (lambda: gui_progress_track().transpose(Image.Transpose.TRANSPOSE), nine_slice(5, 16, 2)),
    "widget/fader_fill": (lambda: gui_progress_fill().transpose(Image.Transpose.TRANSPOSE), nine_slice(3, 16, 1)),
    "widget/fader_knob": (lambda: gui_progress_knob().transpose(Image.Transpose.TRANSPOSE), None),
    "widget/mixer_knob": (gui_mixer_knob, None),
    **{f"icon/{n}": ((lambda n=n: gui_icon(n)), None) for n in ICON_GLYPHS},
    "icon/led_on": (lambda: gui_led(True), None),
    "icon/led_off": (lambda: gui_led(False), None),
}
