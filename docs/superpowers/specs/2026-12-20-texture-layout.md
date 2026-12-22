# Texture layout

Goal: find a texture by its block, read it like a vanilla one, and review one family at a time.

## Decisions

- **Family folders.** `textures/block/<family>/` and `textures/item/<family>/` (`amplifier`, `mixer`, `speaker/home`,
  `speaker/linked`, `speaker/portable`, `stand`, `player`, `machine`, `material`, `cable`, `tool`, `part`). The folder
  is picked by name prefix in `tools/textures/folders.py`, the single source. Vanilla's block atlas reads `block/`
  recursively, so nothing else changes in game. The datagen keeps flat names, and `datagen/model/Textures` adds the
  folder on output from the files on disk. It fails on a missing texture or on two textures with one name.
- **GUI sprites.** `gui/sprites/widget/` (windows, bars, faders) and `gui/sprites/icon/` (icons, LEDs), like vanilla's
  `widget/` and `icon/`. `container/` is unchanged.
- **No more 64x64 sheets.** Models drawn face by face get 16x16 textures named by side: `_front` (north), `_back`
  (south), `_side` (east/west), `_top`, `_bottom`. Faces smaller than 6 px go to `_parts`. A face larger than a block
  gets its own texture, a multiple of 16. As in vanilla (stonecutter side, lectern), each side's largest face sits
  where it is on the block (default uv), the others go in the free space around it, else in `_parts`, and the rest
  stays transparent. A side whose name is taken by a named face (dyed grille, back with LED) sends its faces to
  `_parts`. Faces keep a 1 px extruded border against mipmap bleeding, clipped at the texture's edge.
- **Named faces placed like vanilla.** A face with its own texture (an amp's front or back, a grille) sits where it is
  on the block, vanilla's default uv, and the rest stays transparent, like `stonecutter_side` or `sculk_sensor_side`.
  It used to be tiled, which showed an amp's back twice. A face that does not fit there stays in the top-left corner.
- **Generator split.** `gen_textures.py` only assembles the family modules (`FAMILIES`). `pixels.py` holds the palette.
- **Previews.** `art/textures/preview/<kind>_<family>.png`: each texture at x8 in a 16x16 cell, with its name
  underneath. A 32x32 texture is shown whole.

## Checks

- All 2,585 faces of the 97 generated models show the same pixels as with the sheets (script comparison against the
  previous commit).
- Every `ravecraft:` texture reference of the models exists, and every block texture is used.
- `./gradlew build` and `./gradlew codeQuality` pass. In game: not checked yet.
