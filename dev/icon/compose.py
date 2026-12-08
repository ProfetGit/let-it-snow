#!/usr/bin/env python3
"""Concept stills: crop each Blockbench render, add background, outline and flakes -> out/<name>.png (512)."""
from pathlib import Path
from PIL import Image, ImageFilter, ImageDraw

OUT = Path(__file__).parent / "out"
SPR = OUT.parent / "sprites"
S = 512


def sprite(name, k):
    f = Image.open(SPR / f"{name}.png").convert("RGBA")
    return f.resize((f.width * k, f.height * k), Image.NEAREST)


def crop(name, margin):
    im = Image.open(OUT / f"{name}_raw.png").convert("RGBA")
    box = im.getchannel("A").getbbox()
    side = int(max(box[2] - box[0], box[3] - box[1]) * margin)
    cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
    return im.crop((cx - side // 2, cy - side // 2, cx + side // 2, cy + side // 2))


def flat(bg, shadow=None):
    base = Image.new("RGBA", (64, 64), bg + (255,))
    if shadow:
        ImageDraw.Draw(base).ellipse((8, 47, 56, 61), fill=shadow + (255,))
    return base.resize((S, S), Image.NEAREST)


def outlined(base, art):
    line = Image.new("RGBA", (S, S), (14, 18, 36, 0))
    line.putalpha(art.getchannel("A").filter(ImageFilter.MaxFilter(13)))
    return Image.alpha_composite(Image.alpha_composite(base, line), art)


def flakes(pic, places):
    for name, x, y, k in places:
        pic.alpha_composite(sprite(name, k), (x, y))


pic = outlined(flat((196, 116, 84), (160, 90, 66)), crop("spruce", 1.14).resize((S, S), Image.NEAREST))
flakes(pic, [("flake", 28, 40, 6), ("flake", 420, 96, 6), ("flake_s", 400, 24, 6), ("flake_s", 60, 200, 6)])
pic.convert("RGB").save(OUT / "spruce.png")

art = crop("player", 1.0)
art = art.crop(art.getchannel("A").getbbox())
w = int(art.width * 480 / art.height)
art = art.resize((w, 480), Image.NEAREST)
layer = Image.new("RGBA", (S, S))
layer.paste(art, ((S - w) // 2, 40))
pic = outlined(flat((58, 112, 160)), layer)
flakes(pic, [("flake", 24, 30, 6), ("flake_s", 450, 50, 6), ("flake_s", 40, 190, 6), ("puff", 370, 250, 9)])
pic.convert("RGB").save(OUT / "player.png")

inner = crop("globe", 1.0)
inner = inner.crop(inner.getchannel("A").getbbox())
inner = inner.resize((350, int(inner.height * 350 / inner.width)), Image.NEAREST)
scene = Image.new("RGBA", (S, S))
scene.paste(inner, (81, 408 - inner.height))
mask = Image.new("L", (64, 64))
ImageDraw.Draw(mask).ellipse((9.5, 5.5, 54, 50), fill=255)
mask = mask.resize((S, S), Image.NEAREST)
back = sprite("globe_back", 8)
inside = back.copy()
inside.alpha_composite(scene)
flakes(inside, [("flake", 120, 100, 4), ("flake_s", 330, 90, 6), ("flake_s", 390, 190, 4), ("flake_s", 230, 60, 4), ("flake_s", 100, 240, 4), ("flake", 300, 160, 2)])
globe = Image.new("RGBA", (S, S))
globe.paste(inside, (0, 0), Image.composite(back.getchannel("A"), Image.new("L", (S, S)), back.getchannel("A")))
globe.alpha_composite(sprite("globe_front", 8))
globe.alpha_composite(sprite("globe_base", 8))
outlined(flat((92, 52, 108), (70, 38, 84)), globe).convert("RGB").save(OUT / "globe.png")
