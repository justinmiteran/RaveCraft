"""Block models drawn face by face: each cube face is a small image, one pixel per model unit. Like vanilla's furnace or
lectern, the faces of a model go into 16x16 textures named after the side of the block they face, <id>_front, _back,
_side, _top and _bottom, and the small ones (knobs, feet, jacks) into <id>_parts; a face larger than a block gets a
texture of its own, 32x32 or more. Named faces (the dyed grille, the back with its LED) keep their own texture, and
take the side's name: that side's other faces then go into _parts.
Writes the block model JSON and the Blockbench source of the same geometry."""
from __future__ import annotations

import base64
import io
import json
import math
import uuid
from pathlib import Path
from typing import NamedTuple

from PIL import Image

from folders import block_ref, folder

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/ravecraft"
ART = ROOT / "art/models"
UV = 16     # model uv units of any texture, whatever its size; also the side of a packed texture, in pixels
ROLES = {"north": "front", "south": "back", "east": "side", "west": "side", "up": "top", "down": "bottom"}
PARTS = "parts"
SMALL = 6  # a face whose both edges are shorter goes into _parts
SIDES = {"west": (0, 0), "down": (0, 1), "north": (0, 2), "east": (1, 0), "up": (1, 1), "south": (1, 2)}


def img(w, h, c=(0, 0, 0, 0)):
    return Image.new("RGBA", (w, h), c)


def put(i, x, y, c):
    if 0 <= x < i.width and 0 <= y < i.height:
        i.putpixel((x, y), (*c[:3], 255))


def flat(c):
    return lambda w, h: img(w, h, (*c, 255))


class Face(NamedTuple):
    """A face with its own texture: {@code <id>_<key>}, tinted when {@code tint} is set."""
    image: Image.Image
    key: str
    tint: bool = False
    box: tuple | None = None  # the part of the image this face shows, in pixels; the whole image when None


class Cube(NamedTuple):
    start: list
    end: list
    faces: dict
    rotation: dict | None = None


class Model:
    def __init__(self):
        self.cubes = []

    def cube(self, start, end, mat, only=None, rotation=None, **faces):
        """Adds a cube of material {@code mat}, with the given faces; {@code only} limits the faces it has."""
        dx, dy, dz = (max(1, math.ceil(end[k] - start[k])) for k in range(3))
        sizes = dict(north=(dx, dy), south=(dx, dy), east=(dz, dy), west=(dz, dy), up=(dx, dz), down=(dx, dz))
        self.cubes.append(Cube(start, end, {n: faces[n] if n in faces else mat(*sizes[n])
                                            for n in only or sizes}, rotation))

    def add(self, other):
        self.cubes += other.cubes
        return self

    def images(self):
        """The (side, image) of every face that has no texture of its own."""
        return [(side, f) for c in self.cubes for side, f in c.faces.items() if not isinstance(f, Face)]

    def named(self):
        return {f.key: f.image for c in self.cubes for f in c.faces.values() if isinstance(f, Face)}

    def spot(self, key):
        """Where the named face {@code key} sits in its texture: where it is on the block, like vanilla's low blocks
        (the stonecutter's side fills the bottom rows), or the top-left corner when the face does not fit there."""
        for cube in self.cubes:
            for side, f in cube.faces.items():
                if isinstance(f, Face) and f.key == key and f.box is None:
                    return block_spot(cube, side, f.image)
        return 0, 0

    def textures(self):
        """The texture of each named face, holding it at its {@link spot}."""
        return {key: padded(image, self.spot(key)) for key, image in self.named().items()}


def extruded(image):
    """The image with its edge pixels repeated once around it, so that mipmaps do not mix neighbouring faces."""
    w, h = image.size
    out = img(w + 2, h + 2)
    for y in range(h + 2):
        for x in range(w + 2):
            out.putpixel((x, y), image.getpixel((min(max(x - 1, 0), w - 1), min(max(y - 1, 0), h - 1))))
    return out


def role_of(side, image, reserved):
    """The texture a face goes into: its side's, or _parts when it is small or a named face holds the side."""
    role = ROLES[side]
    return PARTS if role in reserved or max(image.size) < SMALL else role


class Texture:
    """A square texture being filled with faces, row by row, each face extruded unless it fills the texture alone."""

    def __init__(self, n, fill):
        self.image = fill(n, n)
        self.x = self.y = self.row = self.count = 0

    def place(self, face):
        """Puts {@code face} in, returning its top-left corner, or None when it does not fit."""
        n = self.image.width
        alone = face.width + 2 > n or face.height + 2 > n
        if alone and self.count:
            return None
        tile = face if alone else extruded(face)
        if self.x + tile.width > n:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        if self.y + tile.height > n:
            return None
        self.image.paste(tile, (self.x, self.y))
        spot = (self.x, self.y) if alone else (self.x + 1, self.y + 1)
        self.x, self.row, self.count = self.x + tile.width, max(self.row, tile.height), self.count + 1
        return spot


def pack(models, fill):
    """The textures holding every distinct face of the models, by role (front, front_2, parts...), and where each
    image went: its role and top-left corner."""
    reserved = {key for m in models for key in m.named()}
    images = {}
    for m in models:
        for side, i in m.images():
            images.setdefault(i.tobytes() + bytes(i.size), (role_of(side, i, reserved), i))
    textures, spots = {}, {}
    for base in [*dict.fromkeys(ROLES.values()), PARTS]:
        group = sorted(((k, i) for k, (r, i) in images.items() if r == base), key=lambda e: (-e[1].height, -e[1].width, e[0]))
        open_ = []
        for key, i in group:
            for role, t in open_:
                spot = t.place(i)
                if spot:
                    break
            else:
                role = base if not open_ else f"{base}_{len(open_) + 1}"
                t = Texture(UV * math.ceil(max(*i.size, UV) / UV), fill)
                open_.append((role, t))
                spot = t.place(i)
            spots[key] = (role, *spot, t.image.width)
        textures |= {role: t.image for role, t in open_}
    return textures, spots


def particle(textures):
    """The texture shown by breaking particles: the sides, else the first one."""
    return "side" if "side" in textures else next(iter(textures))


def texture_side(image):
    """The side of the square texture of a named face: 16, or the next multiple of 16 for a larger face."""
    return UV * math.ceil(max(*image.size, UV) / UV)


def block_spot(cube, side, image):
    """The top-left corner of a face in a 16x16 texture laid out like the block, vanilla's default uv; (0, 0) when the
    face does not fit there."""
    (x1, y1, z1), (x2, y2, z2) = cube.start, cube.end
    u, v = {"north": (16 - x2, 16 - y2), "south": (x1, 16 - y2), "east": (16 - z2, 16 - y2), "west": (z1, 16 - y2),
            "up": (x1, z1), "down": (x1, 16 - z2)}[side]
    u, v = math.floor(u), math.floor(v)
    n = texture_side(image)
    return (u, v) if 0 <= u and 0 <= v and u + image.width <= n and v + image.height <= n else (0, 0)


def padded(image, at=(0, 0)):
    """A square texture holding a face at {@code at}, transparent elsewhere like vanilla's: the model never reads it."""
    out = img(texture_side(image), texture_side(image))
    out.paste(image, at)
    return out


def face_json(cube, side, face, spots, named):
    if isinstance(face, Face):
        n, (u, v) = texture_side(face.image), named[face.key]
        x0, y0, x1, y1 = face.box or (0, 0, *face.image.size)
        uv, ref = [c * UV / n for c in (u + x0, v + y0, u + x1, v + y1)], face.key
    else:
        ref, x, y, n = spots[face.tobytes() + bytes(face.size)]
        uv = [v * UV / n for v in (x, y, x + face.width, y + face.height)]
    out = {"uv": uv, "texture": "#" + ref}
    high, axis = SIDES[side]
    if not cube.rotation and (cube.end if high else cube.start)[axis] == 16 * high:
        out["cullface"] = side
    if isinstance(face, Face) and face.tint:
        out["tintindex"] = 0
    return out


def elements(model, spots):
    out, named = [], {key: model.spot(key) for key in model.named()}
    for c in model.cubes:
        e = {"from": c.start, "to": c.end}
        if c.rotation:
            e["rotation"] = c.rotation
        e["faces"] = {n: face_json(c, n, f, spots, named) for n, f in c.faces.items()}
        out.append(e)
    return out


def textures(name, model, spots):
    roles = sorted({role for role, *_ in spots.values()})
    packed = {role: block_ref(f"{name}_{role}") for role in roles}
    return {"particle": packed[particle(packed)]} | packed | {k: block_ref(f"{name}_{k}") for k in sorted(model.named())}


def write_model(name, suffix, model, spots):
    """{@code models/block/<name><suffix>.json}."""
    data = {"parent": "minecraft:block/block", "textures": textures(name, model, spots), "elements": elements(model, spots)}
    path = ASSETS / f"models/block/{name}{suffix}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8", newline="\n")


def write_source(name, model, spots, images):
    """The Blockbench source: same geometry, textures embedded."""
    refs = list(images)
    uid = lambda *k: str(uuid.uuid5(uuid.NAMESPACE_OID, "/".join(map(str, (name, *k)))))
    els = []
    for n, e in enumerate(elements(model, spots)):
        faces = {s: {"uv": f["uv"], "texture": refs.index(f["texture"][1:])} | (
            {"tint": 0} if "tintindex" in f else {}) for s, f in e["faces"].items()}
        faces |= {s: {"uv": [0, 0, 0, 0], "texture": None} for s in SIDES if s not in faces}
        el = {"uuid": uid("cube", n), "name": f"part_{n}", "type": "cube", "from": e["from"], "to": e["to"],
              "origin": [8, 8, 8], "box_uv": False, "autouv": 0, "color": 0, "faces": faces}
        if "rotation" in e:
            r = e["rotation"]
            el["origin"] = r["origin"]
            el["rotation"] = [r["angle"] if r.get("axis") == a else r.get(a, 0) for a in "xyz"]
        els.append(el)
    texs = []
    for n, (key, image) in enumerate(images.items()):
        b = io.BytesIO()
        image.save(b, "PNG")
        texs.append({"uuid": uid("texture", key), "id": str(n), "name": f"{key}.png", "path": "", "folder": f"block/{folder(name)}",
                     "namespace": "ravecraft", "particle": key == particle(images), "width": image.width,
                     "height": image.height, "uv_width": UV, "uv_height": UV, "visible": True, "internal": True,
                     "saved": False, "source": "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()})
    data = {"meta": {"format_version": "5.0", "model_format": "java_block", "box_uv": False}, "name": name,
            "resolution": {"width": UV, "height": UV}, "elements": els, "groups": [],
            "outliner": [e["uuid"] for e in els], "textures": texs}
    (ART / f"{name}.bbmodel").write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8", newline="\n")
