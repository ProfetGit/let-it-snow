#!/usr/bin/env python3
"""Compose the 240 Blockbench frames: background, shadow, outline, outer snow, gold shine.
python3 compose_anim.py [red|purple]  -> out/icon_<name>.webp (512), icon_<name>_256.webp, icon_<name>.png"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = Path(__file__).parent
OUT, SPR, FRAMES = HERE / "out", HERE / "sprites", HERE / "frames"
S, FPS, LEN = 512, 60, 4.0
LOOKS = {
    "red": dict(ramp=[(29, (178, 42, 50)), (39, (148, 29, 42)), (99, (116, 20, 36))], shadow=(78, 10, 28), line=(40, 8, 20)),
    "purple": dict(ramp=[(29, (122, 76, 142)), (39, (98, 57, 118)), (99, (76, 42, 94))], shadow=(52, 26, 66), line=(20, 12, 36)),
}


def clamp(v):
    return max(0.0, min(1.0, v))


def hop(t):
    """The globe stays put (director, 2026-12-08)."""
    return 0


def sprite(name, n):
    f = Image.open(SPR / f"{name}.png").convert("RGBA")
    return f.resize((f.width * n, f.height * n), Image.NEAREST)


def main():
    look = LOOKS[sys.argv[1] if len(sys.argv) > 1 else "red"]
    name = sys.argv[1] if len(sys.argv) > 1 else "red"
    files = sorted(FRAMES.glob("f_*.png"))
    assert len(files) == int(FPS * LEN), f"{len(files)} frames"

    first = Image.open(files[0]).convert("RGBA")
    box = first.getchannel("A").point(lambda a: 255 if a > 4 else 0).getbbox()
    side = int(max(box[2] - box[0], box[3] - box[1]) * 1.11)
    cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2 - int(side * 0.008)
    crop = (cx - side // 2, cy - side // 2, cx - side // 2 + side, cy - side // 2 + side)

    G = 64
    bg = Image.new("RGBA", (G, G))
    px = bg.load()
    for y in range(G):
        for x in range(G):
            d = math.hypot(x - 32, y - 30)
            px[x, y] = next(c for r, c in look["ramp"] if d < r) + (255,)
    bg = bg.resize((S, S), Image.NEAREST)
    floor_y = (box[3] - crop[1]) * S / side

    rnd = random.Random(11)
    snow = [(rnd.random() * S, rnd.random(), rnd.choice((4, 4, 4, 8)), rnd.choice((1, 1, 2)), rnd.random() * 6.28) for _ in range(34)]
    big = sprite("flake", 5)
    mid = sprite("flake_s", 4)
    frames = []
    lid = Image.open(OUT / "lid_front.png").convert("RGBA")
    for i, f in enumerate(files):
        t = i / FPS
        h = int(round(hop(t) / 2) * 2)
        raw = Image.open(f).convert("RGBA")
        raw.alpha_composite(lid)
        art = raw.crop(crop).resize((S, S), Image.NEAREST)

        # a glint runs across the gold once a loop
        u = (t - 2.95) / 0.75
        if 0 < u < 1:
            a = art.load()
            pos = -40 + u * (S + 330)
            for y in range(int(S * 0.62), S):
                x0 = int(pos - y * 0.6)
                for x in range(max(0, x0), min(S, x0 + 34)):
                    r, g, b, al = a[x, y]
                    if al and r > 170 and g > 115 and b < 175 and r - b > 55:
                        k = 0.85 if 8 <= x - x0 < 24 else 0.45
                        a[x, y] = (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (235 - b) * k), al)

        layer = Image.new("RGBA", (S, S))
        layer.paste(art, (0, -h))
        pic = bg.copy()
        d = ImageDraw.Draw(pic)
        shrink = max(0, h) * 1.2
        rx, ry = 232 - shrink, 44 - shrink * 0.2
        sh = Image.new("L", (G, G))
        ImageDraw.Draw(sh).ellipse(((S / 2 - rx) / 8, (floor_y - 30 - ry) / 8, (S / 2 + rx) / 8, (floor_y - 30 + ry) / 8), fill=255)
        pic.paste(Image.new("RGBA", (S, S), look["shadow"] + (255,)), (0, 0), sh.resize((S, S), Image.NEAREST))

        for x, y0, size, k, ph in snow:
            y = (y0 * (S + 16) + k * (S + 16) * t / LEN) % (S + 16) - 12
            xx = x + math.sin(2 * math.pi * t / LEN * k + ph) * 9
            xx, y = int(xx // 4 * 4), int(y // 4 * 4)
            d = ImageDraw.Draw(pic)
            d.rectangle((xx, y, xx + size - 1, y + size - 1), fill=(255, 255, 255) if size > 4 else (255, 222, 226) if name == "red" else (222, 206, 236))

        solid = layer.getchannel("A").point(lambda a: 255 if a > 4 else 0)
        line = Image.new("RGBA", (S, S), look["line"] + (0,))
        line.putalpha(solid.filter(ImageFilter.MaxFilter(11)))
        pic.alpha_composite(line)
        pic.alpha_composite(layer)

        w = 2 * math.pi * t / LEN
        pic.alpha_composite(big, (12, 20 + 4 * round(1.4 * math.sin(w))))
        pic.alpha_composite(big, (444, 44 + 4 * round(1.4 * math.sin(w + 2.2))))
        for fx, fy, ph in ((16, 168, 0.0), (478, 152, 2.0)):
            tw = (t / LEN * 2 + ph / 6.28) % 1
            if tw < 0.5:
                s = mid if 0.12 < tw < 0.38 else sprite("flake_s", 2)
                pic.alpha_composite(s, (fx + (mid.width - s.width) // 2, fy + (mid.height - s.height) // 2))
        frames.append(pic.convert("RGB"))

    ms = [round((i + 1) * 1000 / FPS) - round(i * 1000 / FPS) for i in range(len(frames))]
    for size, suffix in ((512, ""), (256, "_256")):
        fr = frames if size == 512 else [f.resize((size, size), Image.NEAREST) for f in frames]
        path = OUT / f"icon_{name}{suffix}.webp"
        fr[0].save(path, save_all=True, append_images=fr[1:], duration=ms, loop=0, lossless=True, quality=80, method=4)
        print(path.name, path.stat().st_size // 1024, "KiB")
    frames[0].save(OUT / f"icon_{name}.png")
    seq = OUT / f"seq_{name}"
    seq.mkdir(exist_ok=True)
    for i, f in enumerate(frames):
        f.save(seq / f"{i:03d}.png")


if __name__ == "__main__":
    main()
