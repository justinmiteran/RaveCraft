"""Inventory icons of the home speakers: a flat front view of each wood's own design, like the linked speakers' icons.
Three textures per speaker: `<id>` the grille alone in grey (tinted in game), `<id>_overlay` the rest of the covered
icon (frame, feet, pod, cap, copper logo) and `<id>_bare` the speaker without its grille. Ported from the sheet the
user picked: the model's own front repainted at icon size, widths even (the painters centre on round(cx)), every
tower 6 wide, accessories laid symmetric by hand, the face's rim in the cabinet's wood."""
from __future__ import annotations

from block_model import img, put
from home_speakers import BLACK, DESIGNS, KINDS, WOODS, front_maker, light, palette, veneer
from linked_speakers import COPPER, COPPER_L, STEEL

TOWER_W = 6
MAX_LIFT = 1.45  # the largest scale-up, so short cabinets do not swell
LEGS = 2  # legs are 2 px tall whatever the model's lift


def _num(v, k):
    if isinstance(v, bool) or not isinstance(v, (int, float)):
        return v
    return max(1, round(v * k)) if isinstance(v, int) else round(v * k, 2)


def scaled(parts, sx, sy):
    """A design's front parts scaled to the icon: positions by axis, sizes by the smaller scale."""
    m, out = min(sx, sy), []
    for kind, *a in parts:
        if kind == "b":
            out.append((kind, round(a[0] * sx), round(a[1] * sx)))
        elif kind == "g":
            inset, base, hole, *g = a
            out.append((kind, inset, base, hole, [(gx * sx, gu * sy, gr * m) for gx, gu, gr in (g[0] if g else [])]))
        else:
            cx, up, *rest = a
            out.append((kind, round(cx * sx, 2), round(up * sy, 2), *[_num(r, m) for r in rest]))
    return out


def grille(face):
    """The perforated grille inside the front's 1 px rim, in grey, and the logo's pixels to leave out of it."""
    w, h = face.size
    g = img(w, h)
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            gx, gy = x - 1, y - 1
            k = 118 if gx % 2 == 1 and gy % 2 == 1 else 220 if (gx + gy) % 2 == 0 else 188
            put(g, x, y, (k, k, k))
    bars = ((-2, 1), (0, 3), (2, 2)) if w >= 8 else ((-1, 2), (1, 3))  # two bars fit a narrow tower
    logo = img(w, h)
    for dx, hg in bars:
        for d in range(hg):
            put(logo, w // 2 + dx, 4 - d, COPPER_L if d == hg - 1 else COPPER)
    g.paste((0, 0, 0, 0), mask=logo.getchannel("A"))
    return g, logo


def layers(wood, kind):
    """The bare icon, then the grille layer and the overlay of the covered icon, each 16 x 16."""
    w, h, _, parts, opts = DESIGNS[wood][KINDS.index(kind)]
    pod, feet, lift, cap = opts.get("pod"), opts.get("feet"), opts.get("lift", 0), opts.get("cap")
    tower = kind == "tower_speaker"
    sy = min(16 / (lift + h + (pod[1] if pod else 0) + (1 if cap else 0)), MAX_LIFT)
    ww = TOWER_W if tower else max(6, 2 * round(min(sy, 14 / w) * w / 2))
    hh = max(5, round(h * sy))
    lh = 0 if not lift else min(LEGS, lift) if feet == "legs" else max(1, round(lift * sy))
    ph = max(3, round(pod[1] * sy)) if pod else 0
    hh = min(hh, 16 - lh - ph - (1 if cap else 0))
    pal = palette(wood)
    x0, y0 = (16 - ww) // 2, 16 - lh - hh
    face = front_maker(veneer(light(pal), False), scaled(parts, ww / w, hh / h))(ww, hh)
    _rim(face, pal)
    body = img(16, 16)
    if pod:
        _pod(body, pal, pod, x0, y0, ww, ph)
    if cap:
        for x in range(x0 - 1, x0 + ww + 1):
            put(body, x, y0 - ph - 1, pal[1] if x in (x0 - 1, x0 + ww) else pal[0])
    _feet(body, pal, feet, x0, ww, 16 - lh)
    bare = body.copy()
    bare.alpha_composite(face, (x0, y0))
    g, logo = grille(face)
    covered = body.copy()
    covered.alpha_composite(face, (x0, y0))
    covered.alpha_composite(logo, (x0, y0))
    gl = img(16, 16)
    gl.alpha_composite(g, (x0, y0))
    covered.paste((0, 0, 0, 0), mask=gl.getchannel("A"))
    return bare, gl, covered


def _rim(face, pal):
    """The face's 1 px rim in the cabinet's wood, like the grille's frame on the block: lit top and left."""
    w, h = face.size
    for x in range(w):
        put(face, x, 0, pal[4])
        put(face, x, h - 1, pal[1])
    for y in range(h):
        put(face, 0, y, pal[4] if y < h - 1 else pal[1])
        put(face, w - 1, y, pal[1])


def _pod(out, pal, pod, x0, y0, ww, ph):
    """The box on top, its front repainted at the cabinet's width."""
    pw, h, _, parts = pod
    out.alpha_composite(front_maker(veneer(light(pal), False), scaled(parts, ww / pw, ph / h))(ww, ph), (x0, y0 - ph))


def _feet(out, pal, feet, x0, ww, ybot):
    """A black plinth 1 px wider on each side, or two feet, legs or spikes 1 px in from each edge."""
    if feet == "plinth":
        for y in range(ybot, 16):
            for x in range(x0 - 1, x0 + ww + 1):
                put(out, x, y, BLACK[2] if y == ybot else BLACK[0])
    elif feet in ("feet", "legs", "spikes"):
        tone = pal[0] if feet == "legs" else STEEL[0 if feet == "feet" else 3]
        for x in (x0 + 1, x0 + ww - 2):
            for y in range(ybot, 16):
                put(out, x, y, tone)


def icons():
    out = {}
    for wood in WOODS:
        for kind in KINDS:
            name = f"{wood}_{kind}"
            out[name] = lambda wd=wood, k=kind: layers(wd, k)[1]
            out[f"{name}_overlay"] = lambda wd=wood, k=kind: layers(wd, k)[2]
            out[f"{name}_bare"] = lambda wd=wood, k=kind: layers(wd, k)[0]
    return out


ITEMS = icons()
