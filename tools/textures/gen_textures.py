"""Texture generator: the mod's ORIGINAL pixel-art textures and block models, produced by code (Pillow, deterministic).

Usage (from repo root):
    python tools/textures/gen_textures.py                 # write every texture, block model + art/textures/preview.png
    python tools/textures/gen_textures.py --only portable_speaker_fabric

Each family module (FAMILIES below) registers its textures in BLOCKS, ANIMATED (frames + frametime, writes the
.png.mcmeta), ITEMS, GUI (sprite path -> (fn, gui scaling or None)), ENTITY or CONTAINERS, and may define
write_models() for its block models. Shared palette and helpers live in pixels.py. A texture retouched by hand
(Blockbench, Aseprite...) must be removed from here, or it will be overwritten.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from PIL import Image

import amplifiers  # the compact and touring amps and the passive crossover
import cable_parts  # parts of the linked speakers and their cables
import digital_mixer  # the digital mixer
import gui_sprites  # sprites shared by the screens
import home_speaker_icons  # inventory icons of the home speakers
import home_speakers  # bookshelf speakers, towers and home subs in each wood
import linked_speakers  # tops, subs, their grille, the stands and the media player
import machines  # coil winder, its products and the machine screens
import materials  # shale family, ores, raw materials
import mixers  # the analog mixer
import network_tester  # the hand-held network tester
import portable_speakers  # the portable and party speakers, and the mod logo
from pixels import S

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

FAMILIES = [portable_speakers, materials, machines, cable_parts, network_tester, linked_speakers, amplifiers, mixers,
            digital_mixer, home_speakers, home_speaker_icons, gui_sprites]


def merged(table):
    """One family table, e.g. BLOCKS, merged over every family in order."""
    out = {}
    for family in FAMILIES:
        out |= getattr(family, table, {})
    return out


BLOCKS, ANIMATED, ITEMS, ENTITY, CONTAINERS = (merged(t) for t in ("BLOCKS", "ANIMATED", "ITEMS", "ENTITY", "CONTAINERS"))
GUI = gui_sprites.GUI | machines.GUI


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
    for name, fn in ENTITY.items():
        if args.only and args.only != name:
            continue
        ENTITY_DIR.mkdir(parents=True, exist_ok=True)
        img = fn(); img.save(ENTITY_DIR / f"{name}.png"); tiles.append((name, img))
    for name, fn in CONTAINERS.items():
        if args.only and args.only != name:
            continue
        CONTAINER_DIR.mkdir(parents=True, exist_ok=True)
        fn().save(CONTAINER_DIR / f"{name}.png")
        print("wrote container", name)

    if not args.only:
        # Mod icon (mod menu): the logo, scaled up without smoothing.
        portable_speakers.logo().resize((128, 128), Image.NEAREST).save(ICON)
        for family in FAMILIES:
            if hasattr(family, "write_models"):
                family.write_models()
    if tiles:
        preview_sheet(tiles).save(PREVIEW)
    for name, _ in tiles:
        print("wrote", name)
    print("preview:", PREVIEW.relative_to(ROOT))


if __name__ == "__main__":
    main()
