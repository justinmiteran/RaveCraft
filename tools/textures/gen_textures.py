"""Texture generator: the mod's ORIGINAL pixel-art textures and block models, produced by code (Pillow, deterministic).

Usage (from repo root):
    python tools/textures/gen_textures.py                 # write every texture, block model + art/textures/preview/<family>.png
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

from PIL import Image, ImageDraw

import amplifiers  # the compact and touring amps and the passive crossover
import cable_parts  # parts of the linked speakers and their cables
import chain_hoist  # the motor a line array column hangs from
import digital_mixer  # the digital mixer
import gui_sprites  # sprites shared by the screens
import hoist_remote  # the remote of the chain hoists
import home_speaker_icons  # inventory icons of the home speakers
import home_speakers  # bookshelf speakers, towers and home subs in each wood
import line_array  # the line array speaker, the festival sub and the bumper
import linked_speakers  # tops, subs, their grille, the stands and the media player
import machines  # coil winder, its products and the machine screens
import materials  # shale family, ores, raw materials
import mixers  # the analog mixer
import network_tester  # the hand-held network tester
import portable_speakers  # the portable and party speakers, and the mod logo
import rave_wall  # the rave sub, mid and high
from folders import folder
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
PREVIEW = ROOT / "art/textures/preview"  # one sheet per family: block_amplifier.png, item_part.png, gui.png...

FAMILIES = [portable_speakers, materials, machines, cable_parts, network_tester, linked_speakers, line_array, rave_wall,
            chain_hoist, hoist_remote, amplifiers, mixers, digital_mixer, home_speakers, home_speaker_icons, gui_sprites]


def merged(table):
    """One family table, e.g. BLOCKS, merged over every family in order."""
    out = {}
    for family in FAMILIES:
        out |= getattr(family, table, {})
    return out


BLOCKS, ANIMATED, ITEMS, ENTITY, CONTAINERS = (merged(t) for t in ("BLOCKS", "ANIMATED", "ITEMS", "ENTITY", "CONTAINERS"))
GUI = gui_sprites.GUI | machines.GUI


def in_folder(root, name):
    """{@code root/<family folder>/<name>.png}, its folder created."""
    path = root / folder(name) / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    return path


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
    path = in_folder(BLOCK_DIR, name)
    strip.save(path)
    path.with_name(path.name + ".mcmeta").write_text(
        json.dumps({"animation": {"frametime": frametime}}, indent=2) + "\n", encoding="utf-8")
    return frames[0]


def preview_sheet(tiles, scale=8, cols=6):
    """The tiles at x{scale}, a 16x16 texture per cell like vanilla's (larger ones scaled down), name underneath."""
    pad, label = 8, 26
    cell = S * scale
    rows = (len(tiles) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (cell + pad) + pad, rows * (cell + pad + label) + pad), (40, 40, 40, 255))
    draw = ImageDraw.Draw(sheet)
    for i, (name, img) in enumerate(tiles):
        x, y = pad + (i % cols) * (cell + pad), pad + (i // cols) * (cell + pad + label)
        k = max(1, max(img.size) // S)  # a 32x32 texture shows whole, at x4
        big = img.resize((img.width * scale // k, img.height * scale // k), Image.NEAREST)
        sheet.paste(big, (x, y), big)
        for line, text in enumerate((name[:22], name[22:44])):
            draw.text((x, y + cell + 2 + 11 * line), text, fill=(220, 220, 220, 255))
    return sheet


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", help="generate a single texture by name")
    args = ap.parse_args()
    BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    ITEM_DIR.mkdir(parents=True, exist_ok=True)
    PREVIEW.mkdir(parents=True, exist_ok=True)

    tiles, saved = [], set(ANIMATED)
    for name, fn in BLOCKS.items():
        if args.only and args.only != name:
            continue
        out = fn()  # one texture, or a model's packed textures by role
        for full, img in (out.items() if isinstance(out, dict) else [("", out)]):
            full = f"{name}_{full}" if full else name
            assert full not in saved, f"two block textures named {full}"
            saved.add(full)
            img.save(in_folder(BLOCK_DIR, full)); tiles.append((f"block/{folder(full)}", full, img))
    for name, (fn, ft) in ANIMATED.items():
        if args.only and args.only != name:
            continue
        frames = fn()
        save_animated(name, frames, ft)
        tiles += [(f"block/{folder(name)}", f"{name}#{i}", f) for i, f in enumerate(frames[:3])]
    for name, fn in ITEMS.items():
        if args.only and args.only != name:
            continue
        img = fn(); img.save(in_folder(ITEM_DIR, name)); tiles.append((f"item/{folder(name)}", name, img))
    for name, (fn, scaling) in GUI.items():
        if args.only and args.only != name:
            continue
        img = fn(); save_gui(name, img, scaling); tiles.append(("gui", name, img))
    for name, fn in ENTITY.items():
        if args.only and args.only != name:
            continue
        ENTITY_DIR.mkdir(parents=True, exist_ok=True)
        img = fn(); img.save(ENTITY_DIR / f"{name}.png"); tiles.append(("entity", name, img))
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
    for group in dict.fromkeys(group for group, _, _ in tiles):
        sheet = preview_sheet([(name, img) for g, name, img in tiles if g == group])
        sheet.save(PREVIEW / f"{group.replace('/', '_')}.png")
    for _, name, _ in tiles:
        print("wrote", name)
    print("previews:", PREVIEW.relative_to(ROOT))


if __name__ == "__main__":
    main()
