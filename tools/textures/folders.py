"""The family folder of each block and item texture: textures/block/<folder>/<name>.png, and the same under item/.

The datagen finds the textures where this table puts them (datagen/model/Textures.java), so a new family only needs a
line here. First match wins; an item texture with no match is a crafting part.
"""
from __future__ import annotations

WOODS = "oak spruce birch jungle acacia dark_oak mangrove cherry pale_oak bamboo crimson warped".split()

FOLDERS = [  # (folder, name prefixes)
    ("speaker/portable", ("portable_speaker", "party_speaker")),
    ("speaker/home", tuple(f"{wood}_" for wood in WOODS)),
    ("speaker/linked", ("rubber_top", "rubber_sub", "molded_top", "molded_sub", "speaker_grille")),
    ("speaker/line_array", ("line_array", "festival_sub")),
    ("speaker/rave", ("rave_",)),
    ("hoist", ("chain_hoist",)),
    ("stand", ("speaker_tripod", "speaker_truss")),
    ("player", ("media_player",)),
    ("amplifier", ("compact_amplifier", "touring_amplifier", "festival_amplifier", "system_processor",
                   "passive_crossover", "line_splitter")),
    ("mixer", ("analog_mixer", "digital_mixer")),
    ("machine", ("coil_winder", "magnetizer", "etcher", "extruder")),
    ("cable", ("audio_cable",)),
    ("tool", ("network_tester", "hoist_remote")),
    ("material", ("shale", "oil_shale", "polished_shale", "chiseled_shale", "deepslate_neodymium_ore", "raw_neodymium",
                  "neodymium_block", "neodymium_ingot", "silicon", "bitumen")),
]
PART = "part"


def folder(name):
    """The family folder of the texture {@code name}, e.g. amplifier for touring_amplifier_front."""
    for found, prefixes in FOLDERS:
        if name.startswith(prefixes):
            return found
    return PART


def block_ref(name):
    """The model reference of the block texture {@code name}: ravecraft:block/<folder>/<name>."""
    return f"ravecraft:block/{folder(name)}/{name}"
