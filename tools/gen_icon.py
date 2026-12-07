#!/usr/bin/env python3
"""Generates the launcher icons (legacy + adaptive) and the 512px store icon from SVG.

Usage: python3 tools/gen_icon.py
"""
import os
import subprocess

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app/src/main/res")
STORE = os.path.join(ROOT, "store")
TMP = os.path.join(ROOT, "tools/svg/icon")
os.makedirs(TMP, exist_ok=True)
os.makedirs(STORE, exist_ok=True)

KNIGHT = [
    "M26 80 C26 62 33 54 42 46 C35 46 29 49 24 46 C19 42 20 36 25 31 L36 20 L38 11 L47 18 "
    "C52 15 60 16 66 21 C77 30 80 52 75 80 Z",
    "M22 80 h56 a3 3 0 0 1 3 3 v4 a3 3 0 0 1 -3 3 h-56 a3 3 0 0 1 -3 -3 v-4 a3 3 0 0 1 3 -3 Z",
]
KNIGHT_DETAIL = ["M47 26 C54 30 60 38 61 50", "M52 24 C60 28 66 38 66 52", "M26 38 L33 37", "M28 43 C31 45 35 45 38 43"]

DEFS = """
<defs>
  <radialGradient id="bg" cx="0.5" cy="0.38" r="0.8">
    <stop offset="0" stop-color="#25407F"/><stop offset="0.55" stop-color="#101E47"/><stop offset="1" stop-color="#060C22"/>
  </radialGradient>
  <linearGradient id="gold" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#FFF6D6"/><stop offset="0.45" stop-color="#F2D676"/><stop offset="1" stop-color="#B98A2C"/>
  </linearGradient>
  <linearGradient id="ring" x1="0" y1="0" x2="1" y2="1">
    <stop offset="0" stop-color="#F7E08A"/><stop offset="0.5" stop-color="#C99A31"/><stop offset="1" stop-color="#F2D676"/>
  </linearGradient>
  <radialGradient id="glow" cx="0.5" cy="0.5" r="0.5">
    <stop offset="0" stop-color="#F2D676" stop-opacity="0.35"/><stop offset="1" stop-color="#F2D676" stop-opacity="0"/>
  </radialGradient>
  <linearGradient id="shade" x1="0" y1="0" x2="1" y2="0">
    <stop offset="0" stop-color="#fff" stop-opacity="0.35"/><stop offset="0.5" stop-color="#fff" stop-opacity="0"/>
    <stop offset="1" stop-color="#000" stop-opacity="0.25"/>
  </linearGradient>
</defs>
"""


def knight_group(cx, cy, scale):
    # knight art is drawn in a 100x100 box; centre it on (cx, cy)
    tx, ty = cx - 50 * scale, cy - 52 * scale
    g = [f'<g transform="translate({tx} {ty}) scale({scale})">']
    g.append('<g stroke="#5E4108" stroke-width="2.4" stroke-linejoin="round">')
    for d in KNIGHT:
        g.append(f'<path d="{d}" fill="url(#gold)"/>')
    g.append("</g>")
    for d in KNIGHT:
        g.append(f'<path d="{d}" fill="url(#shade)"/>')
    g.append('<g fill="none" stroke="#8A6414" stroke-width="1.7" stroke-linecap="round">')
    for d in KNIGHT_DETAIL:
        g.append(f'<path d="{d}"/>')
    g.append("</g>")
    g.append('<circle cx="41" cy="30" r="2.6" fill="#2A1A00"/>')
    g.append("</g>")
    return "\n".join(g)


def sparkle(x, y, r, op=0.9):
    return (f'<path d="M{x} {y-r} Q{x} {y} {x+r} {y} Q{x} {y} {x} {y+r} Q{x} {y} {x-r} {y} Q{x} {y} {x} {y-r} Z" '
            f'fill="#FFF3C4" opacity="{op}"/>')


def full_icon_svg(size=512, shape="square"):
    s = size
    if shape == "round":
        clip = f'<clipPath id="c"><circle cx="{s/2}" cy="{s/2}" r="{s/2}"/></clipPath>'
    elif shape == "flat":  # store icon: full square, the store applies its own mask
        clip = f'<clipPath id="c"><rect width="{s}" height="{s}"/></clipPath>'
    else:
        clip = f'<clipPath id="c"><rect width="{s}" height="{s}" rx="{s*0.2}"/></clipPath>'
    k = s / 512.0
    ring = ""
    if shape == "round":
        ring = f'<circle cx="{s/2}" cy="{s/2}" r="{s/2 - 22*k}" fill="none" stroke="url(#ring)" stroke-width="{9*k}"/>'
    else:
        rr = 0 if shape == "flat" else s * 0.2 - 22 * k
        ring = (f'<rect x="{22*k}" y="{22*k}" width="{s-44*k}" height="{s-44*k}" rx="{max(rr, 28*k)}" fill="none" '
                f'stroke="url(#ring)" stroke-width="{9*k}"/>')
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {s} {s}" width="{s}" height="{s}">
{DEFS}{clip}
<g clip-path="url(#c)">
<rect width="{s}" height="{s}" fill="url(#bg)"/>
<circle cx="{s/2}" cy="{s*0.5}" r="{s*0.42}" fill="url(#glow)"/>
{ring}
{sparkle(s*0.2, s*0.24, 20*k)}{sparkle(s*0.82, s*0.3, 14*k, 0.8)}{sparkle(s*0.86, s*0.72, 11*k, 0.7)}
{knight_group(s/2, s*0.53, 4.1*k)}
</g></svg>"""


def foreground_svg(size):
    """Adaptive icon foreground: transparent, artwork inside the central 66% safe zone."""
    s = size
    k = s / 108.0
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {s} {s}" width="{s}" height="{s}">
{DEFS}
<circle cx="{s/2}" cy="{s/2}" r="{s*0.31}" fill="url(#glow)"/>
{sparkle(s*0.3, s*0.3, 5*k)}{sparkle(s*0.72, s*0.34, 3.6*k, 0.8)}{sparkle(s*0.68, s*0.7, 3*k, 0.7)}
{knight_group(s/2, s*0.52, 0.52*k)}
</svg>"""


def background_svg(size):
    s = size
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {s} {s}" width="{s}" height="{s}">
{DEFS}
<rect width="{s}" height="{s}" fill="url(#bg)"/>
<rect x="{s*0.2}" y="{s*0.2}" width="{s*0.6}" height="{s*0.6}" rx="{s*0.12}" fill="none" stroke="url(#ring)" stroke-width="{s*0.012}" opacity="0.85"/>
</svg>"""


def render(svg, out, px):
    name = os.path.join(TMP, os.path.basename(out) + ".svg")
    with open(name, "w") as f:
        f.write(svg)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), "-o", out, name], check=True)


LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
ADAPTIVE = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

for dens, px in LEGACY.items():
    render(full_icon_svg(512, "square"), os.path.join(RES, f"mipmap-{dens}", "ic_launcher.png"), px)
    render(full_icon_svg(512, "round"), os.path.join(RES, f"mipmap-{dens}", "ic_launcher_round.png"), px)
for dens, px in ADAPTIVE.items():
    render(foreground_svg(432), os.path.join(RES, f"mipmap-{dens}", "ic_launcher_foreground.png"), px)
    render(background_svg(432), os.path.join(RES, f"mipmap-{dens}", "ic_launcher_background.png"), px)
render(full_icon_svg(512, "flat"), os.path.join(STORE, "icon-512.png"), 512)
print("icons written")
