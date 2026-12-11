"""The compact and touring amplifiers and the passive crossover icon: block textures, icons and, with
`python tools/textures/amplifiers.py`, the block models and their Blockbench sources. All original; the user picked
each design from rendered proposals (compact: level meters; touring: copper face with handles; crossover: two coils).
Both amps are 8 pixels high, so that two fit in one block of a future rack."""
from __future__ import annotations

from block_model import Face, Model, img, pack, padded, put, write_model, write_source
from linked_speakers import (BLUE, FRAMES, FRAMETIME, COPPER, COPPER_L, EQ_LOGO, LED_DARK, LED_LIT, ORANGE, SCREEN, SCREEN_EDGE,
                             STEEL, bouncing_bars, eq_color, front, knob, rubber, socket, steel)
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
# Rear sockets, texture x of their left column on the 8 px rear, in socket order: inputs A, B on steel, outputs A, B
# on copper, each B left of its A seen from behind (SocketSpots.AMP_X),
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
    """Inputs A and B on a plain steel plate, outputs A and B on a copper-edged one, 2 px of rubber between them; the
    dot over each socket tells what the mode routes there: A (orange), B (blue), nothing (grey)."""
    i = rubber(16, H, 4)
    for x0, power in ((0, False), (9, True)):
        for yy in range(5):
            for xx in range(7):
                edge = power and (yy in (0, 4) or xx in (0, 6))
                put(i, x0 + xx, 2 + yy, COPPER if edge else STEEL[2] if yy == 0 else STEEL[0])
    for x, dot in zip(SOCKETS_X, MODE_DOTS[mode]):
        socket(i, x, SOCKET_Y)
        put(i, x + 1, 1, dot)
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


def block_textures():
    out = {}
    for name, shape in AMPS.items():
        out[name] = lambda s=shape: pack([s()], rubber)[0]
        for mode in MODE_DOTS:
            suffix = "" if mode == "stereo" else f"_{mode}"
            out[f"{name}_back{suffix}"] = lambda m=mode: padded(back_face(m))
        out[f"{name}_front"] = lambda s=shape: padded(s(OFF).named()["front"])
        out[f"{name}_front_on_off_off"] = lambda s=shape: padded(s(ON).named()["front"])
    return out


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
                                                   [padded(s(st, t).named()["front"]) for t in range(FRAMES)], FRAMETIME)
    return out


def icons():
    out = {"passive_crossover": passive_crossover}
    for name, shape in AMPS.items():
        out[name] = lambda s=shape: icon(s, OFF)
        out[f"{name}_on"] = lambda s=shape: icon(s, ON)
    return out


BLOCKS = block_textures()
ANIMATED = animated_fronts()
ITEMS = icons()


def main():
    for name, shape in AMPS.items():
        sheet, spots = pack([shape()], rubber)
        write_model(name, "", shape(), spots)
        write_model(name, "_back", back(), spots)
        whole = shape().add(back())
        write_source(name, whole, spots, {"sheet": sheet} | {k: padded(i) for k, i in whole.named().items()})
    print("wrote the models of", ", ".join(AMPS))


if __name__ == "__main__":
    main()
