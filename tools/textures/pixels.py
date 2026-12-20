"""Shared palette and pixel helpers of the generated textures: 16x16 tiles, the palette C, grain, casing, inset."""
from __future__ import annotations

import random

from PIL import Image, ImageDraw

S = 16

# --- Palette: keep it small and shared so every texture looks like the same mod.
C = {
    "out": (22, 24, 30),        # outline / deepest shadow
    "case_d": (44, 48, 58),
    "case": (62, 67, 80),
    "case_l": (86, 92, 108),
    "case_h": (118, 125, 142),  # bevel highlight
    "rivet": (140, 148, 166),
    "accent_d": (20, 110, 130),
    "accent": (40, 200, 220),
    "accent_l": (150, 245, 255),
    "white": (235, 250, 255),
}


def rgba(c, a=255):
    return (*c, a)


def new(fill=None):
    return Image.new("RGBA", (S, S), rgba(fill) if fill else (0, 0, 0, 0))


def px(img, x, y, c, a=255):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), rgba(c, a))


def rect(img, x0, y0, x1, y1, c):
    ImageDraw.Draw(img).rectangle([x0, y0, x1, y1], fill=rgba(c))


def grain(img, seed, amount=1):
    """Subtle per-pixel value jitter, vanilla-style (no smooth gradients)."""
    rnd = random.Random(seed)
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            if a == 0:
                continue
            d = rnd.choice((-6, 0, 0, 0, 5)) * amount
            img.putpixel((x, y), (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a))


def casing(seed):
    """Bevelled metal panel with corner rivets, lit from the top-left."""
    img = new(C["case"])
    grain(img, seed)
    for i in range(S):
        px(img, i, 0, C["out"]); px(img, i, S - 1, C["out"])
        px(img, 0, i, C["out"]); px(img, S - 1, i, C["out"])
    for i in range(1, S - 1):
        px(img, i, 1, C["case_h"]); px(img, 1, i, C["case_h"])
        px(img, i, S - 2, C["case_d"]); px(img, S - 2, i, C["case_d"])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px(img, x, y, C["rivet"]); px(img, x + 1, y + 1, C["case_d"])
    return img


def inset(img, x0, y0, x1, y1, fill):
    """Recessed window: dark top/left lip, light bottom/right lip."""
    rect(img, x0, y0, x1, y1, fill)
    for x in range(x0, x1 + 1):
        px(img, x, y0 - 1, C["case_d"]); px(img, x, y1 + 1, C["case_l"])
    for y in range(y0, y1 + 1):
        px(img, x0 - 1, y, C["case_d"]); px(img, x1 + 1, y, C["case_l"])
