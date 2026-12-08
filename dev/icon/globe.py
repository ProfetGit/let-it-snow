#!/usr/bin/env python3
"""Frame the three snow-globe renders: background, outline, flakes -> out/globe_v1..3.png."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).parent / "out"
SPR = OUT.parent / "sprites"
S = 512


def background(v, bb):
    G = 64
    bg = Image.new("RGBA", (G, G), (92, 52, 108, 255))
    if v >= 2:
        px = bg.load()
        for y in range(G):
            for x in range(G):
                d = math.hypot(x - 32, y - 30)
                if v >= 3:
                    ramp = [(29, (122, 76, 142)), (39, (98, 57, 118)), (99, (76, 42, 94))]
                else:
                    ramp = [(24, (116, 70, 134)), (33, (100, 58, 118)), (40, (82, 45, 98)), (99, (66, 34, 82))]
                px[x, y] = next(c for r, c in ramp if d < r) + (255,)
    ImageDraw.Draw(bg).ellipse((bb[0] / 8 - 2, bb[3] / 8 - 11, bb[2] / 8 + 2, bb[3] / 8 + 2), fill=(52, 26, 66, 255))
    return bg.resize((S, S), Image.NEAREST)


def stamp(pic, name, x, y, n):
    f = Image.open(SPR / f"{name}.png").convert("RGBA")
    pic.alpha_composite(f.resize((f.width * n, f.height * n), Image.NEAREST), (x, y))


for v in (1, 2, 3):
    im = Image.open(OUT / f"g_v{v}_raw.png").convert("RGBA")
    box = im.getchannel("A").point(lambda a: 255 if a > 4 else 0).getbbox()
    side = int(max(box[2] - box[0], box[3] - box[1]) * 1.08)
    cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
    art = im.crop((cx - side // 2, cy - side // 2, cx + side // 2, cy + side // 2)).resize((S, S), Image.NEAREST)
    solid = art.getchannel("A").point(lambda a: 255 if a > 4 else 0)
    bg = background(v, solid.getbbox())
    line = Image.new("RGBA", (S, S), (20, 12, 36, 0))
    line.putalpha(solid.filter(ImageFilter.MaxFilter(11)))
    pic = Image.alpha_composite(Image.alpha_composite(bg, line), art)
    flakes = [("flake", 14, 22, 5), ("flake", 446, 44, 5), ("flake_s", 466, 190, 5), ("flake_s", 16, 190, 5)]
    if v >= 3:
        flakes = [("flake", 14, 22, 5), ("flake", 446, 44, 5), ("flake_s", 18, 176, 4),
                  ("flake_s", 152, 178, 3), ("flake_s", 368, 152, 3), ("flake_s", 262, 120, 2)]
    for f in flakes:
        stamp(pic, *f)
    pic.convert("RGB").save(OUT / f"globe_v{v}.png")
