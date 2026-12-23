"""The line array: the speaker (two modules in a block, one model per place in the column), the festival sub and the
bumper. All original; the user picked each shape from rounds of rendered proposals. A module is drawn straight at
y 4..12 and z 1.5..14, then moved and turned to its pose, the same one as ColumnCurve.java (ColumnCurveTest compares)."""
from __future__ import annotations

import math

import linked_speakers as ls
from block_model import Cube, Face, Model, flat, img, pack, put, write_model, write_source
from linked_speakers import LED_DARK, rubber, shell, steel

AIMS_DEG = (0, 0, 1, 2, 4, 6, 9, 12, 16)  # by place: 0 on the ground, 1 to 8 hanging
CENTRE, MODULE_BOTTOM, MODULE_TOP, HINGE_Z = 8, 4, 12, 2
STEP = .05  # parts that would share a plane, and flicker, are this far apart


# --- The curve ---
def turned(y, z, pose):
    """The point (y, z) of a straight module once in its pose (up, back, aim)."""
    up, back, aim = pose
    a = math.radians(-aim)
    y, z = y - CENTRE, z - CENTRE
    return CENTRE + y * math.cos(a) - z * math.sin(a) + up, CENTRE + y * math.sin(a) + z * math.cos(a) + back


def block_poses(hook, aim):
    """The poses of the upper and lower modules of a block hanging from the front edge {@code hook}, and its foot."""
    out = []
    for _ in range(2):
        y, z = turned(MODULE_TOP, HINGE_Z, (0, 0, aim))
        out.append((hook[0] - y, hook[1] - z, aim))
        hook = turned(MODULE_BOTTOM, HINGE_Z, out[-1])
    return out, hook


def poses():
    """The two poses of each place; a hanging block starts where the one above ends."""
    top = (16, HINGE_Z)
    out, hook = [block_poses(top, AIMS_DEG[0])[0]], top
    for aim in AIMS_DEG[1:]:
        pair, (y, z) = block_poses(hook, aim)
        out.append(pair)
        hook = (y + 16, z)
    return out


def posed(model, pose):
    up, back, aim = (round(v, 4) for v in pose)
    move = lambda p: [round(p[0], 4), round(p[1] + up, 4), round(p[2] + back, 4)]  # noqa: E731
    turn = {"origin": move([CENTRE] * 3), "axis": "x", "angle": -aim} if aim else None
    out = Model()
    out.cubes = [Cube(move(c.start), move(c.end), c.faces, turn) for c in model.cubes]
    return out


# --- The speaker ---
def small_driver(i, x0, y0, n, ring=ls.STEEL):
    """A woofer of n pixels across, lit from the top left."""
    r = n / 2
    for y in range(n):
        for x in range(n):
            dx, dy = x + .5 - r, y + .5 - r
            d, lit = math.hypot(dx, dy), -(dx + dy) / (r * 1.41)
            if d > r + .15:
                continue
            if d > r - 1:
                c = ring[3] if lit > .3 else ring[2] if lit > -.3 else ring[0]
            elif d > r - 2:
                c = ls.CONE[0] if lit > 0 else ls.CONE[2]
            elif d > max(1, r * .3):
                c = ls.CONE[max(0, min(4, round(2 - lit * 1.8)))]
            else:
                c = ls.COPPER_CONE[4] if lit > .1 else ls.COPPER_CONE[2]
            put(i, x0 + x, y0 + y, c)


def cheek(m, x, thin):
    """The steel side of a module at x 0 or 15, with its two link plates; {@code thin} is taken off the parts that the
    modules above and below overlap."""
    x0, x1 = x + thin, x + 1 - thin
    face = steel(6, 6)
    m.cube([x0, 4, 3.5], [x1, 12, 8], steel)
    m.cube([x, 5, 8], [x + 1, 11, 11], steel, west=face.crop((0, 0, 3, 6)), east=face.crop((3, 0, 6, 6)))
    m.cube([x, 5, 13], [x + 1, 11, 14], steel, west=face.crop((5, 0, 6, 6)), east=face.crop((0, 0, 1, 6)))
    m.cube([x0, 3, 1.5 + thin], [x1, 13, 3.5], steel)  # the front link, the hinge
    m.cube([x0, 4, 11], [x1, 12, 13], steel)  # the rear link, which sets the angle, and its copper pin
    m.cube([x0 - .2, 7, 11.5], [x1 + .2, 8, 12.5], flat(ls.COPPER))


def module(covered, led=None):
    """Two drivers and a slot horn in a steel touring frame. The lower module, the one with a {@code led}, has the
    socket plate, and slightly thinner links."""
    m = Model()
    front = rubber(14, 6)
    small_driver(front, 0, 0, 6)
    small_driver(front, 8, 0, 6)
    for x, c in ((6, ls.STEEL[3]), (7, ls.STEEL[0])):  # the slot horn: a lit rim and a dark one
        for y in range(6):
            put(front, x, y, ls.STEEL[3] if y == 0 else c)
    m.cube([1, 5, 2.5], [15, 11, 8], rubber, only=["north", "up", "down"], north=front)
    m.cube([1, 5, 8], [15, 11, 14], rubber, only=["north", "south", "up", "down"])
    for y in (4, 11):
        m.cube([1, y, 2], [15, y + 1, 3], steel)
    for x in (0, 15):
        cheek(m, x, STEP if led else 0)
    if led:  # placed so that the sockets are at mid-height of the module
        plate = ls.back(img(10, 7), led)
        m.cube([3, 4.5, 13.5], [13, 11.5, 14 + STEP], flat(ls.STEEL[0]), south=Face(plate, "back", box=(0, 0, 10, 7)))
    if covered:
        grille = Face(ls.grille(14, 6), "grille", True, (0, 0, 14, 6))
        m.cube([1, 5, 2.2], [15, 11, 2.6], rubber, north=grille)
        ls.logo(m, 11, 10, 2.2)
    return m


def line_array(covered, led=LED_DARK, place=0):
    upper, lower = poses()[place]
    return posed(module(covered), upper).add(posed(module(covered, led), lower))


# --- The festival sub ---
def festival_sub(covered, led=LED_DARK):
    """Two 18-inch side by side, a port slot above and below, link plates on top of the cheeks."""
    m = Model()
    front = shell(14, 16, 5)
    small_driver(front, 0, 4, 7, ls.SHELL[1:])
    small_driver(front, 7, 4, 7, ls.SHELL[1:])
    for x in range(1, 13):
        for y in (1, 13):
            put(front, x, y, ls.HOLE)
            put(front, x, y + 1, ls.SHELL[0])
    m.cube([1, 0, 2], [15, 16, 15], shell, only=["north", "south", "up", "down"], north=front,
           south=Face(ls.back(shell(14, 16, 3), led), "back"))
    # The plates stand out of the cheeks, and of the plates of a sub beside this one.
    for x, x0, x1, top in ((0, -STEP, 1 - STEP, 16 + STEP), (15, 15 + STEP, 16 + STEP, 16 + STEP / 2)):
        m.cube([x, 0, 1], [x + 1, 16, 15], shell)
        for z in (1.5, 11):
            m.cube([x0, 13, z], [x1, top, z + 2], steel)
    if covered:
        m.cube([1, .5, 1.4], [15, 15.5, 2], shell, north=Face(ls.grille(14, 15), "grille", True))
        ls.logo(m, 10.5, 14, 1.4)
    return m


# --- The bumper ---
def links(m, bottom, top):
    """Adds a chain of flat links in the middle of the block, every other one turned a quarter."""
    for n in range(math.ceil((top - bottom - .5) / 1.5)):
        y0, y1 = bottom + 1.5 * n, min(bottom + 2 + 1.5 * n, top)
        dx, dz = (.5, .15) if n % 2 else (.15, .5)
        m.cube([8 - dx, y0, 8 - dz], [8 + dx, y1, 8 + dz], flat(ls.STEEL[1 if n % 2 else 2]))
    return m


def bumper():
    """A flat steel frame on the link plates of the first speaker, its shackle carried up to the ceiling by a chain."""
    m = Model()
    m.cube([0, 2, 1], [16, 4, 15], steel)
    for x in (0, 15):  # thinner than the links of the first speaker, which reach into them
        m.cube([x + STEP, 0, 1.5 + STEP], [x + 1 - STEP, 2, 3.5 - STEP], steel)
        m.cube([x, 0, 11], [x + 1, 2, 13], steel)
    m.cube([7, 4, 7], [9, 6, 9], steel)
    return links(m, 6, 16)


def bumper_icon():
    """The bumper from the front, its chain two pixels wide so that it stays centred."""
    i = img(16, 16)
    for y in range(10):
        for x in (7, 8):
            put(i, x, y, ls.STEEL[0] if y % 3 == 2 else ls.STEEL[3 if x == 7 else 1])
    m = bumper()
    m.cubes = m.cubes[:6]  # without the chain
    i.alpha_composite(ls.front(m))
    return i


# --- What gen_textures writes ---
SPEAKERS = {"line_array": (line_array, rubber), "festival_sub": (festival_sub, shell)}
BUMPER = "line_array_bumper"
BLOCKS = {BUMPER: lambda: pack([bumper()], steel)[0]}
ITEMS = {BUMPER: bumper_icon}
for _name, (_shape, _mat) in SPEAKERS.items():
    BLOCKS |= ls.speaker_textures(_name, _shape, _mat)
    ITEMS |= ls.speaker_icons(_name, _shape)


def write_models():
    """Writes the block models, one per place for the speaker, and their Blockbench sources."""
    for name, (shape, mat) in SPEAKERS.items():
        ls.write_speaker(name, shape, mat)
    spots = ls.speaker_sheet(line_array, rubber)[1]
    for place in range(1, len(AIMS_DEG)):
        for suffix, covered in (("", True), ("_bare", False)):
            write_model("line_array", f"_place_{place}{suffix}", line_array(covered, place=place), spots)
    sheet, spots = pack([bumper()], steel)
    write_model(BUMPER, "", bumper(), spots)
    write_source(BUMPER, bumper(), spots, sheet)
