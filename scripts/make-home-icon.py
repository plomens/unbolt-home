#!/usr/bin/env python3
"""Generate the Unbolt Home launcher icon set from layered SVG masters.

One geometry, four gradient variants (default / dark / green / violet) plus a
monochrome set, rendered crisp at every density with cairosvg, then given a
baked neon glow so the
adaptive foreground layer carries its own halo on any launcher background.
Run from the source tree:  python3 scripts/make-home-icon.py
Masters are kept in docs/icon/ so the artwork stays editable.
"""
import io
import pathlib
import cairosvg
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "res"
MASTERS = ROOT / "docs" / "icon"
MASTERS.mkdir(parents=True, exist_ok=True)

DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

PALETTES = {
    "foreground": (["#A5F3FC", "#818CF8", "#F0ABFC"], ["#ECFEFF", "#67E8F9", "#C084FC"]),
    "foreground_dark": (["#FFFFFF", "#E2E8F0", "#B6C3D6"], ["#FFFFFF", "#F1F5F9", "#CBD5E1"]),
    "foreground_green": (["#A7F3D0", "#4ADE80", "#2DD4BF"], ["#ECFDF5", "#6EE7B7", "#22D3EE"]),
    "foreground_violet": (["#DDD6FE", "#C084FC", "#F472B6"], ["#FAF5FF", "#F0ABFC", "#F9A8D4"]),
}

BG_SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">
<defs>
<radialGradient id="bg" cx="38%" cy="24%" r="95%">
<stop offset="0%" stop-color="#2A4180"/><stop offset="42%" stop-color="#14224A"/>
<stop offset="76%" stop-color="#0B132A"/><stop offset="100%" stop-color="#05080F"/>
</radialGradient>
<radialGradient id="bloom" cx="50%" cy="50%" r="50%">
<stop offset="0%" stop-color="#FFFFFF" stop-opacity="0.34"/>
<stop offset="100%" stop-color="#FFFFFF" stop-opacity="0"/>
</radialGradient>
<linearGradient id="vig" x1="0" y1="0" x2="0" y2="1">
<stop offset="60%" stop-color="#000000" stop-opacity="0"/>
<stop offset="100%" stop-color="#000000" stop-opacity="0.42"/>
</linearGradient>
<pattern id="dots" width="9" height="9" patternUnits="userSpaceOnUse">
<circle cx="1.1" cy="1.1" r="0.8" fill="#FFFFFF" fill-opacity="0.085"/>
</pattern>
</defs>
<rect width="108" height="108" fill="url(#bg)"/>
<rect width="108" height="108" fill="url(#dots)"/>
<ellipse cx="34" cy="13" rx="48" ry="28" fill="url(#bloom)"/>
<circle cx="54" cy="54" r="46" fill="none" stroke="#FFFFFF" stroke-opacity="0.10" stroke-width="0.7"/>
<rect width="108" height="108" fill="url(#vig)"/>
</svg>
"""

BOLT = "M58 54 L45.5 69.5 L52 69.5 L49.5 76.5 L64 62.5 L57.5 62.5 Z"
BOLT_FACET = "M58 54 L45.5 69.5 L50 69.5 L56.5 60.5 Z"

# Adaptive icons draw a 108dp layer but launchers mask it to the central 72dp
# (66dp safe zone). The raw artwork reached r=45dp, so roofs, sparkles and the
# baked glow were cut off around the edges. Scaling the
# glyph about the centre keeps solid pixels inside the safe circle (r<=33dp)
# and the halo inside the mask.
SAFE_SCALE = 0.72

def fg_svg(name, stops, bolt_stops, mono=False):
    if mono:
        fg, bolt = "#FFFFFF", "#FFFFFF"
        body_fill, bolt_stroke = "none", "none"
        gloss = ""
        sh_op = "0"
    else:
        fg, bolt = "url(#fg)", "url(#bolt)"
        body_fill, bolt_stroke = "url(#body)", "#0A1122"
        gloss = '<polygon points="34,47 54,47 42,83 31,83 31,62" fill="#FFFFFF" opacity="0.10"/>'
        sh_op = "0.35"
    defs = ""
    if not mono:
        f1, f2, f3 = stops; b1, b2, b3 = bolt_stops
        defs = f"""<defs>
<linearGradient id="fg" x1="0" y1="0" x2="1" y2="1">
<stop offset="0%" stop-color="{f1}"/><stop offset="52%" stop-color="{f2}"/><stop offset="100%" stop-color="{f3}"/>
</linearGradient>
<linearGradient id="body" x1="0" y1="0" x2="0" y2="1">
<stop offset="0%" stop-color="#2F447E"/><stop offset="100%" stop-color="#101B36"/>
</linearGradient>
<linearGradient id="bolt" x1="0" y1="0" x2="0.7" y2="1">
<stop offset="0%" stop-color="{b1}"/><stop offset="55%" stop-color="{b2}"/><stop offset="100%" stop-color="{b3}"/>
</linearGradient>
<clipPath id="bodyClip"><rect x="31" y="47" width="46" height="36" rx="9"/></clipPath>
</defs>"""
    facet = '' if mono else f'<path d="{BOLT_FACET}" fill="#FFFFFF" opacity="0.5"/>'
    hi_op = "0" if mono else "0.4"
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">
{defs}
<g transform="translate(54 54) scale({SAFE_SCALE}) translate(-54 -54)">
<g fill="none" stroke="#000000" stroke-opacity="{sh_op}" stroke-width="8" stroke-linecap="round" stroke-linejoin="round" transform="translate(0 2)">
<polyline points="21,50 54,21.5 87,50"/>
</g>
<rect x="31" y="49" width="46" height="36" rx="9" fill="#000000" opacity="{sh_op}"/>
<g clip-path="url(#bodyClip)">{gloss}</g>
<rect x="31" y="47" width="46" height="36" rx="9" fill="{body_fill}" stroke="{fg}" stroke-width="7"/>
<polyline points="21,50 54,21.5 87,50" fill="none" stroke="{fg}" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"/>
<polyline points="28.5,46 54,26 79.5,46" fill="none" stroke="#FFFFFF" stroke-opacity="{hi_op}" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/>
<path d="{BOLT}" fill="#000000" opacity="{sh_op}" transform="translate(0 1.8)"/>
<path d="{BOLT}" fill="{bolt}" stroke="{bolt_stroke}" stroke-width="1.7" stroke-linejoin="round"/>
{facet}
<path d="M25 20 L26.2 22.8 L29 24 L26.2 25.2 L25 28 L23.8 25.2 L20 24 L23.8 22.8 Z" fill="#FFFFFF" opacity="0.9"/>
<path d="M84 26.5 L84.9 28.6 L87 29.5 L84.9 30.4 L84 32.5 L83.1 30.4 L81 29.5 L83.1 28.6 Z" fill="#FFFFFF" opacity="0.65"/>
</g>
</svg>
"""

def render(svg, px):
    return cairosvg.svg2png(bytestring=svg.encode(), output_width=px, output_height=px)

def add_glow(png, px):
    """Bake a two-pass neon halo under the crisp foreground (not for mono)."""
    img = Image.open(io.BytesIO(png)).convert("RGBA")
    out = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    for radius, alpha_scale, bright, sat in ((px * 0.05, 0.85, 1.55, 1.4), (px * 0.018, 0.6, 1.8, 1.25)):
        blurred = img.filter(ImageFilter.GaussianBlur(max(1.5, radius)))
        rgb = ImageEnhance.Color(blurred.convert("RGB")).enhance(sat)
        rgb = ImageEnhance.Brightness(rgb).enhance(bright)
        a = blurred.split()[3].point(lambda v: int(v * alpha_scale))
        out.alpha_composite(Image.merge("RGBA", (*rgb.split(), a)))
    out.alpha_composite(img)
    buf = io.BytesIO(); out.save(buf, "PNG")
    return buf.getvalue()

def composite(bg_png, fg_png, size):
    bg = Image.open(io.BytesIO(bg_png)).convert("RGBA")
    fg = Image.open(io.BytesIO(fg_png)).convert("RGBA")
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.alpha_composite(bg); out.alpha_composite(fg)
    return out

def main():
    (MASTERS / "ic_launcher_home_background.svg").write_text(BG_SVG)
    jobs = {}
    for name, (stops, bstops) in PALETTES.items():
        svg = fg_svg(name, stops, bstops)
        (MASTERS / f"ic_launcher_home_{name}.svg").write_text(svg)
        jobs[f"ic_launcher_home_{name}"] = svg
    mono = fg_svg("mono", [], [], mono=True)
    (MASTERS / "ic_launcher_home_mono.svg").write_text(mono)
    jobs["ic_launcher_home_mono"] = mono

    for dens, px in DENSITIES.items():
        d = RES / f"mipmap-{dens}"; d.mkdir(parents=True, exist_ok=True)
        bg = render(BG_SVG, px)
        (d / "ic_launcher_home_background.png").write_bytes(bg)
        fg_default = None
        for name, svg in jobs.items():
            png = render(svg, px)
            if not name.endswith("_mono"):
                png = add_glow(png, px)
            (d / f"{name}.png").write_bytes(png)
            if name == "ic_launcher_home_foreground":
                fg_default = png
        legacy = composite(bg, fg_default, px)
        legacy.save(d / "ic_launcher_home.png")
        mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, px - 1, px - 1], fill=255)
        rnd = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        rnd.paste(legacy, (0, 0), mask)
        rnd.save(d / "ic_launcher_home_round.png")

    play = composite(render(BG_SVG, 1024), add_glow(render(jobs["ic_launcher_home_foreground"], 1024), 1024), 1024)
    play.convert("RGB").save(ROOT / "ic_launcher_home-playstore.png")
    check_safe_zone(jobs)
    print("icon set v2 written:", len(DENSITIES), "densities x 8 files + playstore 1024 (glow baked)")


def check_safe_zone(jobs):
    """Gate: adaptive foreground must survive every launcher mask.

    Solid artwork (alpha > 40) has to sit inside the 66dp safe circle
    (radius 33dp); the neon halo (alpha > 10) inside the 36dp visible mask.
    Also keep the monochrome vector's group scale in step with SAFE_SCALE.
    """
    import math
    worst_solid = worst_halo = 0.0
    for dens, px in DENSITIES.items():
        cx = cy = (px - 1) / 2
        for name in jobs:
            if name.endswith("_mono"):
                continue
            a = Image.open(RES / f"mipmap-{dens}" / f"{name}.png").convert("RGBA").getchannel("A")
            data = a.tobytes()
            for th, slot in ((40, "solid"), (10, "halo")):
                best = 0.0
                for i, v in enumerate(data):
                    if v > th:
                        y, x = divmod(i, px)
                        r = math.hypot(x - cx, y - cy)
                        if r > best:
                            best = r
                dp = best / px * 108
                if slot == "solid":
                    worst_solid = max(worst_solid, dp)
                    assert dp <= 33.0, f"{name} [{dens}] solid radius {dp:.1f}dp > 33dp safe zone"
                else:
                    worst_halo = max(worst_halo, dp)
                    assert dp <= 36.0, f"{name} [{dens}] halo radius {dp:.1f}dp > 36dp mask"
    mono = (ROOT / "unbolthome" / "res" / "drawable" / "ic_launcher_home_monochrome.xml").read_text()
    assert f'android:scaleX="{SAFE_SCALE}"' in mono and f'android:scaleY="{SAFE_SCALE}"' in mono, \
        "monochrome vector scale does not match SAFE_SCALE"
    print(f"safe zone ok: solid <= {worst_solid:.1f}dp, halo <= {worst_halo:.1f}dp (limits 33 / 36)")

if __name__ == "__main__":
    main()
