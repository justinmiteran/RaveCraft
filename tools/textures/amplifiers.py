"""The compact, touring and festival amplifiers, the system processor, the line splitter and the passive crossover icon:
block textures, icons and, with `python tools/textures/amplifiers.py`, the block models and their Blockbench sources. All
original; the user picked each design from rendered proposals (compact: level meters; touring: copper face with handles;
festival: brushed silver face, dark steel fins, four meters over their protection LEDs; processor: crossover curve,
output meters and limiter lights; splitter: the compact's rubber with an input LED and four output LEDs; crossover:
two coils).
Both amps are 8 pixels high, so that two fit in one block of a future rack."""
from __future__ import annotations

from block_model import Face, Model, img, pack, padded, put, write_model, write_source
from linked_speakers import (BLUE, FRAMES, FRAMETIME, COPPER, COPPER_L, EQ_LOGO, GLOW, GLOW_L, LED_DARK, LED_LIT, ORANGE,
                             SCREEN, SCREEN_EDGE, STEEL, bouncing_bars, eq_color, front, jack, knob, rubber, steel)
import machine_parts

H = 8
COPPER_D = (150, 82, 50)
# The front states: power, LED of channel A, LED of channel B (the block state values of AmpLed). A LED only lights
# on a powered amp.
LEDS = ("off", "signal", "clip", "protect")
OFF, ON = (False, "off", "off"), (True, "off", "off")
RED, RED_D = (226, 58, 44), (140, 30, 26)
# The meter screen of a clipping channel: dark red behind its bars (the user picked it from rendered proposals).
CLIP_SCREEN, CLIP_EDGE = (70, 16, 14), (46, 10, 9)
# Rear sockets, texture x of their left column on the 8 px rear, in socket order: inputs A, B, outputs A, B,
# each B left of its A seen from behind (SocketSpots.AMP_X),
# symmetric about the middle.
SOCKETS_X, SOCKET_Y = (4, 0, 13, 9), 3
# The dots over in A, in B, out A, out B, per mode (spec 4.3): parallel sends input A to both outputs, bridged only
# to output A.
MODE_DOTS = {"stereo": (ORANGE, BLUE, ORANGE, BLUE), "parallel": (ORANGE, STEEL[1], ORANGE, ORANGE),
             "bridged": (ORANGE, STEEL[1], ORANGE, STEEL[1])}


def top():
    """The top: two vent slots and the equaliser logo, like the media player's."""
    up = rubber(16, 13, 12)
    for y in range(2, 6, 2):
        for x in range(4, 12):
            put(up, x, y, (16, 17, 20))
    for y, row in enumerate(EQ_LOGO):
        for x, c in enumerate(row):
            if c == "#":
                put(up, 4 + x, 7 + y, eq_color(x, y))
    return up.rotate(180)


def back_face(mode="stereo"):
    """Inputs A and B, then outputs A and B over their copper lines; the dot over each socket tells what the mode routes
    there: A (orange), B (blue), nothing (grey)."""
    i = rubber(16, H, 4)
    for k, (x, dot) in enumerate(zip(SOCKETS_X, MODE_DOTS[mode])):
        jack(i, x, SOCKET_Y, dot, COPPER if k >= 2 else None)
    return i


def meters(f, state, x_a, x_b, w, bars, frame):
    """One level meter per output: dark when off; its bars bouncing in the tester colour on a signal; the same with
    a dark red screen behind them when it clips; all red, blinking, when its channel is protected."""
    for channel, (x0, c, led) in enumerate(((x_a, ORANGE, state[1]), (x_b, BLUE, state[2]))):
        red = led == "protect" and frame // (FRAMES // 2) % 2 == 0
        lit, rim = (RED, RED_D) if red else (CLIP_SCREEN, CLIP_EDGE) if led == "clip" else (SCREEN, SCREEN_EDGE)
        for y in range(4):
            for x in range(w):
                put(f, x0 + x, 1 + y, rim if y == 0 or x == 0 else lit)
        if led in ("signal", "clip"):
            bouncing_bars(f, frame, x0 + 1, 4, bars, 3, c, channel)


def body(face):
    """The case without its back, which {@link back} draws: the blockstate picks the front and the back apart."""
    m = Model()
    m.cube([0, 0, 2], [16, H, 15], rubber, only=("north", "east", "west", "up", "down"), north=Face(face, "front"),
           up=top())
    return m


def back():
    """The back alone, flat on the case."""
    m = Model()
    m.cube([0, 0, 15], [16, H, 15], rubber, only=("south",), south=Face(back_face(), "back"))
    return m


def knob_at(m, tx, ty):
    """A knob over front texture pixel (tx, ty): the front is mirrored against the model's x."""
    knob(m, 16 - tx - 2, H - ty - 2, 2)


def compact_amplifier(state=OFF, frame=0):
    """Rubber face, two level meters, a gain knob under each, the power LED between them."""
    f = rubber(16, H, 2)
    meters(f, state, 1, 9, 6, 3, frame)
    put(f, 7, 1, LED_LIT if state[0] else LED_DARK)
    m = body(f)
    knob_at(m, 3, 5)
    knob_at(m, 10, 5)
    return m


def copper_plate(w, h):
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            put(i, x, y, COPPER_L if y == 0 or x == 0 else COPPER_D if y == h - 1 or x == w - 1 else COPPER)
    return i


def handles(m):
    """Two steel rack handles standing out of the face."""
    for x in (0.2, 14.6):
        m.cube([x, 1, 0.6], [x + 1.2, H - 1, 1.2], steel)
        m.cube([x, 1, 1.2], [x + 1.2, 2, 2], steel)
        m.cube([x, H - 2, 1.2], [x + 1.2, H - 1, 2], steel)


def touring_amplifier(state=OFF, frame=0):
    """Copper face, two level meters, two power LEDs, steel handles."""
    f = copper_plate(16, H)
    meters(f, state, 2, 9, 5, 2, frame)
    for x in (7, 8):
        put(f, x, 1, LED_LIT if state[0] else LED_DARK)
    m = body(f)
    handles(m)
    knob_at(m, 4, 5)
    knob_at(m, 10, 5)
    return m


AMPS = {"compact_amplifier": compact_amplifier, "touring_amplifier": touring_amplifier}
PROCESSOR = "system_processor"
AMBER_DARK = (92, 66, 26)
# Processor rear, texture x of the left column: inputs A, B on the top row, over outputs 3 and 4; outputs 1 to 4 on the
# low row from the right seen from behind (SocketSpots.PROCESSOR_X).
PROCESSOR_IN_X, PROCESSOR_IN_Y = (4, 0), 1
PROCESSOR_OUT_X, PROCESSOR_OUT_Y = (13, 9, 4, 0), 4


def processor_back_face():
    """Inputs A (orange) and B (blue), then the four outputs over their copper lines, on the amps' columns."""
    i = rubber(16, H, 4)
    for x, dot in zip(PROCESSOR_IN_X, (ORANGE, BLUE)):
        jack(i, x, PROCESSOR_IN_Y, dot)
    for x in PROCESSOR_OUT_X:
        jack(i, x, PROCESSOR_OUT_Y, None, COPPER)
    return i


def processor_front():
    """Rubber face: the crossover curve screen with the power LED under it, then four output meters, each over its
    limiter light. The block has no signal state, so the meters and the limiter lights stay dark: the screen shows them
    lit."""
    f = rubber(16, H, 2)
    for y in range(5):
        for x in range(6):
            put(f, 1 + x, 1 + y, SCREEN_EDGE if x == 0 or y == 0 else SCREEN)
    for k, h in enumerate((1, 3, 4, 3, 1)):
        for d in range(h):
            put(f, 2 + k, 5 - d, GLOW_L if d == h - 1 else GLOW)
    put(f, 1, 6, LED_LIT)
    for k in range(4):
        x = 8 + 2 * k
        for y in range(1, 5):
            put(f, x, y, LED_DARK)
        put(f, x, 6, AMBER_DARK)
    return f


def processor_body():
    return body(processor_front())


def processor_back():
    m = Model()
    m.cube([0, 0, 15], [16, H, 15], rubber, only=("south",), south=Face(processor_back_face(), "back"))
    return m


def system_processor():
    """The whole processor: one model, since no state changes its look."""
    return processor_body().add(processor_back())


def icon(shape, state):
    """The flat inventory icon: the amp's face."""
    i = img(16, 16)
    i.alpha_composite(front(shape(state)).crop((0, 16 - H, 16, 16)), (0, 4))
    return i


CU = [(132, 64, 42), (160, 82, 54), (188, 102, 68), (214, 126, 86), (236, 154, 110)]
CAP = [(46, 62, 120), (62, 82, 150), (92, 118, 190), (140, 160, 220)]
CERAMIC = [(200, 166, 90), (234, 210, 140)]


def coil(i, cx, cy, r):
    """A copper toroid, lit from the top left, its hole showing the board."""
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** .5
            if r - 1.6 <= d <= r + .4:
                lit = (cx - x) + (cy - y)
                put(i, x, y, CU[4] if lit > 2 else CU[3] if lit > 0 else CU[1] if lit > -2 else CU[0])
            elif d < .8:
                put(i, x, y, (10, 36, 20))


def passive_crossover():
    """Two coils, a resistor and a capacitor on the circuit board."""
    i = machine_parts.ITEMS["circuit_board"]()
    coil(i, 5, 5, 3)
    coil(i, 10, 10, 3)
    for x in range(10, 14):
        put(i, x, 3, CERAMIC[x % 2 == 0])
    put(i, 12, 3, (180, 40, 30))
    for y in range(3):
        put(i, 2, 10 + y, CAP[3] if y == 0 else CAP[2])
        put(i, 3, 10 + y, CAP[1] if y else CAP[2])
        put(i, 4, 10 + y, CAP[0])
    return i


FESTIVAL, SPLITTER = "festival_amplifier", "line_splitter"
SILVER = [(96, 100, 110), (130, 135, 145), (164, 169, 178), (196, 200, 208)]  # brushed silver, darkest first
DARK_STEEL = [(40, 43, 50), (58, 61, 68), (78, 82, 90), (101, 106, 115)]
RECESS, PROTECT_DARK = (30, 32, 38), (80, 22, 20)
WHITE, WHITE_OFF = (236, 236, 240), (96, 98, 106)
# Festival front: texture x of the meters of channels A to D, each 2 wide over its protection LED, and their colours.
FESTIVAL_METERS_X, CHANNEL_COLORS = (7, 9, 11, 13), (ORANGE, BLUE, ORANGE, BLUE)
CHANNELS = "abcd"
# A lit part (meter, LED) is a face of its own just in front of the face, shown by the blockstate over the dark front.
OVERLAY_Z = 1.9
# Splitter front, row 4: the input LED, then outputs 1 to 4 from the left (SocketSpots.SPLITTER_X, seen from the front).
SPLITTER_LEDS_X, SPLITTER_LED_Y = (3, 6, 8, 10, 12), 4
SPLITTER_LEDS = ("input", "output_1", "output_2", "output_3", "output_4")


def rect(i, x, y, w, h, c):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            put(i, xx, yy, c)


def brushed(tones, seed=2):
    """A brushed metal plate: lit top-left edge, dark bottom-right edge, a few lighter streaks inside."""
    def mat(w, h, *_):
        i = img(w, h)
        for y in range(h):
            for x in range(w):
                t = tones[1] if (x * 7 + y * 13 + x * y + seed) % 11 else tones[2]
                if y == 0 or x == 0:
                    t = tones[3]
                if y == h - 1 or (x == w - 1 and w > 1):
                    t = tones[0]
                put(i, x, y, t)
        return i
    return mat


def fins(w, h, *_):
    """Dark steel heatsink fins, lit from the top left."""
    i = img(w, h)
    for y in range(h):
        for x in range(w):
            t = DARK_STEEL[3] if y == 0 or x == 0 else DARK_STEEL[0] if y == h - 1 else DARK_STEEL[1 + (x + y) % 2]
            put(i, x, y, t)
    return i


def festival_meter(f, channel, led, frame):
    """A channel's meter over its protection LED: dark when off, bars bouncing on a signal, on a dark red screen when it
    clips, meter and LED blinking red when protected."""
    x0 = FESTIVAL_METERS_X[channel]
    red = led == "protect" and frame // (FRAMES // 2) % 2 == 0
    lit, rim = (RED, RED_D) if red else (CLIP_SCREEN, CLIP_EDGE) if led == "clip" else (SCREEN, SCREEN_EDGE)
    for y in range(4):
        for x in range(2):
            put(f, x0 + x, 1 + y, rim if y == 0 or x == 0 else lit)
    if led in ("signal", "clip"):
        bouncing_bars(f, frame, x0 + 1, 4, 1, 3, CHANNEL_COLORS[channel], channel)
    put(f, x0 + 1, 6, RED if red else PROTECT_DARK)


def festival_front(powered=False, led="off", frame=0):
    """Brushed silver face: the fins' dark recess on the left, four meters, the power LED top right. Every channel
    shows {@code led}: the blockstate only takes each channel's own column from it."""
    f = brushed(SILVER)(16, H)
    rect(f, 1, 1, 5, 6, RECESS)
    for channel in range(len(CHANNELS)):
        festival_meter(f, channel, led, frame)
    put(f, 15, 1, LED_LIT if powered else LED_DARK)
    return f


def festival_amplifier(powered=False):
    """The touring amp's case with the silver face, and dark steel fins standing out of its recess."""
    m = body(festival_front(powered))
    sides = ("north", "east", "west", "up", "down")
    for x in (11, 13, 15):  # front texture x 1 to 5 is model x 15 to 11
        m.cube([x - 1, 1, 0.8], [x, H - 1, 2], fins, only=sides)
    m.cube([10, 1, 1.7], [15, H - 1, 2], fins, only=sides)
    return m


def festival_back_face(mode="stereo"):
    """Inputs A to D on the top row over outputs A to D with their copper lines, each on its column (SocketSpots.
    FESTIVAL_AMP_X). The dots over the inputs follow the mode: pair A-B on the left half, C-D on the right one, each
    half shown by its pair's mode."""
    i = rubber(16, H, 4)
    for x, dot in zip(SOCKETS_X, MODE_DOTS[mode][:2] * 2):
        jack(i, x, PROCESSOR_IN_Y, dot)
        jack(i, x, PROCESSOR_OUT_Y, None, COPPER)
    return i


def festival_back(pair):
    """The back of pair 0 (A-B, west half) or 1 (C-D, east half), flat on the case."""
    x0 = 8 * pair
    m = Model()
    m.cube([x0, 0, 15], [x0 + 8, H, 15], rubber, only=("south",),
           south=Face(festival_back_face().crop((x0, 0, x0 + 8, H)), "back"))
    return m


def festival_meter_overlay(channel):
    """A channel's meter and protection LED alone, just in front of the face."""
    x = FESTIVAL_METERS_X[channel]
    m = Model()
    m.cube([16 - x - 2, 1, OVERLAY_Z], [16 - x, H - 1, OVERLAY_Z], rubber, only=("north",),
           north=Face(festival_front().crop((x, 1, x + 2, H - 1)), "front"))
    return m


def splitter_front(lit=False):
    """The compact amp's rubber with a dark inset: the green input LED, a separator, then the four white output LEDs."""
    f = rubber(16, H, 2)
    rect(f, 2, 2, 12, 4, SCREEN)
    rect(f, 2, 2, 12, 1, SCREEN_EDGE)
    rect(f, 5, 3, 1, 2, (40, 42, 50))
    for k, x in enumerate(SPLITTER_LEDS_X):
        put(f, x, SPLITTER_LED_Y, (LED_LIT if lit else LED_DARK) if k == 0 else WHITE if lit else WHITE_OFF)
    return f


def splitter_back_face():
    """The input on top in the middle, over the four outputs and their white « copy » lines (SocketSpots.SPLITTER_X)."""
    i = rubber(16, H, 4)
    jack(i, 6, PROCESSOR_IN_Y, None)
    for x in SOCKETS_X:
        jack(i, x, PROCESSOR_OUT_Y, None, WHITE)
    return i


def line_splitter():
    """The whole splitter, dark: its LEDs light as faces of their own."""
    m = body(splitter_front())
    m.cube([0, 0, 15], [16, H, 15], rubber, only=("south",), south=Face(splitter_back_face(), "back"))
    return m


def splitter_led(k):
    """LED {@code k} (the input, then outputs 1 to 4) lit, just in front of the face."""
    x, y = SPLITTER_LEDS_X[k], SPLITTER_LED_Y
    m = Model()
    m.cube([16 - x - 1, H - y - 1, OVERLAY_Z], [16 - x, H - y, OVERLAY_Z], rubber, only=("north",),
           north=Face(splitter_front(True).crop((x, y, x + 1, y + 1)), "front_on"))
    return m


def festival_parts():
    return [festival_amplifier(), festival_back(0), festival_back(1), *map(festival_meter_overlay, range(4))]


def splitter_parts():
    return [line_splitter(), *map(splitter_led, range(len(SPLITTER_LEDS)))]


def big_block_textures():
    """The festival amp's and the splitter's packed and face textures; the lit meters are animated."""
    out = {FESTIVAL: lambda: pack(festival_parts(), rubber)[0],
           f"{FESTIVAL}_front": lambda: padded(festival_front(), (0, 16 - H)),
           f"{FESTIVAL}_front_on": lambda: padded(festival_front(True), (0, 16 - H)),
           SPLITTER: lambda: pack(splitter_parts(), rubber)[0],
           f"{SPLITTER}_front": lambda: padded(splitter_front(), (0, 16 - H)),
           f"{SPLITTER}_front_on": lambda: padded(splitter_front(True), (0, 16 - H)),
           f"{SPLITTER}_back": lambda: padded(splitter_back_face(), (0, 16 - H))}
    for mode in MODE_DOTS:
        suffix = "" if mode == "stereo" else f"_{mode}"
        out[f"{FESTIVAL}_back{suffix}"] = lambda m=mode: padded(festival_back_face(m), (0, 16 - H))
    return out


def festival_meters():
    """The powered fronts with every meter showing one LED state, <amp>_front_<led>: each channel's overlay shows its
    own column of them."""
    return {f"{FESTIVAL}_front_{led}": (lambda s=led: [padded(festival_front(True, s, t), (0, 16 - H))
                                                       for t in range(FRAMES)], FRAMETIME) for led in LEDS[1:]}


def block_textures():
    out = {}
    for name, shape in AMPS.items():
        out[name] = lambda s=shape: pack([s(), back()], rubber)[0]
        for mode in MODE_DOTS:
            suffix = "" if mode == "stereo" else f"_{mode}"
            out[f"{name}_back{suffix}"] = lambda m=mode: padded(back_face(m), back().spot("back"))
        out[f"{name}_front"] = lambda s=shape: s(OFF).textures()["front"]
        out[f"{name}_front_on_off_off"] = lambda s=shape: s(ON).textures()["front"]
    out[PROCESSOR] = lambda: pack([system_processor()], rubber)[0]
    out[f"{PROCESSOR}_front"] = lambda: system_processor().textures()["front"]
    out[f"{PROCESSOR}_back"] = lambda: system_processor().textures()["back"]
    return out | big_block_textures()


def animated_fronts():
    """The powered fronts with a lit LED, <amp>_front_on_<led A>_<led B>: bars only show while a track plays, so they
    always bounce, and a protected channel blinks."""
    out = {}
    for name, shape in AMPS.items():
        for a in LEDS:
            for b in LEDS:
                if a == b == "off":
                    continue
                out[f"{name}_front_on_{a}_{b}"] = (lambda s=shape, st=(True, a, b):
                                                   [s(st, t).textures()["front"] for t in range(FRAMES)], FRAMETIME)
    return out | festival_meters()


def icons():
    out = {"passive_crossover": passive_crossover, PROCESSOR: lambda: icon(lambda _: processor_body(), None),
           FESTIVAL: lambda: icon(festival_amplifier, False), f"{FESTIVAL}_on": lambda: icon(festival_amplifier, True),
           SPLITTER: lambda: icon(lambda _: body(splitter_front()), None)}
    for name, shape in AMPS.items():
        out[name] = lambda s=shape: icon(s, OFF)
        out[f"{name}_on"] = lambda s=shape: icon(s, ON)
    return out


BLOCKS = block_textures()
ANIMATED = animated_fronts()
ITEMS = icons()


def write_models():
    """Writes the block models and their Blockbench sources."""
    for name, shape in AMPS.items():
        sheet, spots = pack([shape(), back()], rubber)
        write_model(name, "", shape(), spots)
        write_model(name, "_back", back(), spots)
        whole = shape().add(back())
        write_source(name, whole, spots, sheet | whole.textures())
    sheet, spots = pack([system_processor()], rubber)
    write_model(PROCESSOR, "", system_processor(), spots)
    write_source(PROCESSOR, system_processor(), spots, sheet | system_processor().textures())
    write_big_models()
    print("wrote the models of", ", ".join([*AMPS, PROCESSOR, FESTIVAL, SPLITTER]))


def write_big_models():
    """The festival amp: its body, the back of each pair and each channel's meter; the splitter: its body and each LED."""
    body_, back_ab, back_cd, *meters_ = festival_parts()
    sheet, spots = pack(festival_parts(), rubber)
    write_model(FESTIVAL, "", body_, spots)
    write_model(FESTIVAL, "_back_ab", back_ab, spots)
    write_model(FESTIVAL, "_back_cd", back_cd, spots)
    for channel, meter in zip(CHANNELS, meters_):
        write_model(FESTIVAL, f"_meter_{channel}", meter, spots)
    whole = festival_amplifier(True)
    whole.cube([0, 0, 15], [16, H, 15], rubber, only=("south",), south=Face(festival_back_face(), "back"))
    write_source(FESTIVAL, whole, spots, sheet | whole.textures())
    splitter, *leds = splitter_parts()
    sheet, spots = pack(splitter_parts(), rubber)
    write_model(SPLITTER, "", splitter, spots)
    for name, led in zip(SPLITTER_LEDS, leds):
        write_model(SPLITTER, f"_{name}", led, spots)
    write_source(SPLITTER, splitter, spots, sheet | splitter.textures())


if __name__ == "__main__":
    write_models()
