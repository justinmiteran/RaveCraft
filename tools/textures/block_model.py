"""Block models drawn face by face: each cube face is a small image, one pixel per model unit. The faces of a model are
packed into one sheet, except the named ones (the dyed grille, the rear with its LED) that get their own texture.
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

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/ravecraft"
ART = ROOT / "art/models"
SHEET = 64  # pixels of a packed sheet
UV = 16     # model uv units of any texture, whatever its size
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
        return [f for c in self.cubes for f in c.faces.values() if not isinstance(f, Face)]

    def named(self):
        return {f.key: f.image for c in self.cubes for f in c.faces.values() if isinstance(f, Face)}


def extruded(image):
    """The image with its edge pixels repeated once around it, so that mipmaps do not mix neighbouring faces."""
    w, h = image.size
    out = img(w + 2, h + 2)
    for y in range(h + 2):
        for x in range(w + 2):
            out.putpixel((x, y), image.getpixel((min(max(x - 1, 0), w - 1), min(max(y - 1, 0), h - 1))))
    return out


def pack(models, fill):
    """One sheet with every distinct face of the models; returns it and where each image went."""
    sheet = img(SHEET, SHEET)
    sheet.paste(fill(SHEET, SHEET))
    images = {i.tobytes() + bytes(i.size): i for m in models for i in m.images()}
    spots, x, y, row = {}, 0, 0, 0
    for key, i in sorted(images.items(), key=lambda e: (-e[1].height, -e[1].width, e[0])):
        face = extruded(i)
        if x + face.width > SHEET:
            x, y, row = 0, y + row, 0
        assert y + face.height <= SHEET, "the sheet is full"
        sheet.paste(face, (x, y))
        spots[key] = (x + 1, y + 1)
        x, row = x + face.width, max(row, face.height)
    return sheet, spots


def texture_side(image):
    """The side of the square texture of a named face: 16, or the next multiple of 16 for a larger face."""
    return UV * math.ceil(max(*image.size, UV) / UV)


def padded(image):
    """A square texture holding a face in its corner, tiled so that no pixel is transparent."""
    n = texture_side(image)
    out = img(n, n)
    for y in range(n):
        for x in range(n):
            out.putpixel((x, y), image.getpixel((x % image.width, y % image.height)))
    return out


def face_json(cube, side, face, spots):
    if isinstance(face, Face):
        n = texture_side(face.image)
        uv, ref = [v * UV / n for v in face.box or (0, 0, *face.image.size)], face.key
    else:
        x, y = spots[face.tobytes() + bytes(face.size)]
        uv, ref = [v * UV / SHEET for v in (x, y, x + face.width, y + face.height)], "sheet"
    out = {"uv": uv, "texture": "#" + ref}
    high, axis = SIDES[side]
    if not cube.rotation and (cube.end if high else cube.start)[axis] == 16 * high:
        out["cullface"] = side
    if isinstance(face, Face) and face.tint:
        out["tintindex"] = 0
    return out


def elements(model, spots):
    out = []
    for c in model.cubes:
        e = {"from": c.start, "to": c.end}
        if c.rotation:
            e["rotation"] = c.rotation
        e["faces"] = {n: face_json(c, n, f, spots) for n, f in c.faces.items()}
        out.append(e)
    return out


def textures(name, model):
    sheet = f"ravecraft:block/{name}"
    return {"particle": sheet, "sheet": sheet} | {k: f"{sheet}_{k}" for k in sorted(model.named())}


def write_model(name, suffix, model, spots):
    """{@code models/block/<name><suffix>.json}."""
    data = {"parent": "minecraft:block/block", "textures": textures(name, model), "elements": elements(model, spots)}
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
        texs.append({"uuid": uid("texture", key), "id": str(n), "name": f"{key}.png", "path": "", "folder": "block",
                     "namespace": "ravecraft", "particle": key == "sheet", "width": image.width,
                     "height": image.height, "uv_width": UV, "uv_height": UV, "visible": True, "internal": True,
                     "saved": False, "source": "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()})
    data = {"meta": {"format_version": "5.0", "model_format": "java_block", "box_uv": False}, "name": name,
            "resolution": {"width": UV, "height": UV}, "elements": els, "groups": [],
            "outliner": [e["uuid"] for e in els], "textures": texs}
    (ART / f"{name}.bbmodel").write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8", newline="\n")
