#!/usr/bin/env python3
"""1536x512 banner from the icon frames (same pixel size as the icon, nothing re-rendered).
python3 compose_banner.py  -> out/banner.webp (60 fps, 4 s), out/banner.png"""
import math
import random

from PIL import Image, ImageDraw, ImageFilter

from compose_anim import FPS, FRAMES, LEN, LOOKS, OUT, sprite

W, H, S, G = 1536, 512, 512, 8
ART_X = 936
CORNER = (4, 2, 1, 1)


def main():
    look = LOOKS["red"]
    files = sorted(FRAMES.glob("f_*.png"))
    assert len(files) == int(FPS * LEN)
    first = Image.open(files[0]).convert("RGBA")
    box = first.getchannel("A").point(lambda a: 255 if a > 4 else 0).getbbox()
    side = int(max(box[2] - box[0], box[3] - box[1]) * 1.11)
    cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2 - int(side * 0.008)
    crop = (cx - side // 2, cy - side // 2, cx - side // 2 + side, cy - side // 2 + side)

    centre = ((ART_X + S / 2) / G, 30)
    bg = Image.new("RGBA", (W // G, H // G))
    px = bg.load()
    for y in range(bg.height):
        for x in range(bg.width):
            d = math.hypot(x - centre[0], y - centre[1])
            px[x, y] = next((c for r, c in look["ramp"][:2] if d < r + 2), look["ramp"][2][1]) + (255,)
    bg = bg.resize((W, H), Image.NEAREST)

    floor_y = (box[3] - crop[1]) * S / side
    sh = Image.new("L", (W // G, H // G))
    mid = ART_X + S / 2
    ImageDraw.Draw(sh).ellipse(((mid - 232) / G, (floor_y - 74) / G, (mid + 232) / G, (floor_y + 14) / G), fill=255)
    bg.paste(Image.new("RGBA", (W, H), look["shadow"] + (255,)), (0, 0), sh.resize((W, H), Image.NEAREST))

    rnd = random.Random(5)
    snow = [(rnd.random() * W, rnd.random(), rnd.choice((4, 4, 4, 8)), rnd.choice((1, 1, 2)), rnd.random() * 6.28) for _ in range(80)]
    title, tag = sprite("banner_title", 8), sprite("banner_tagline", 6)
    tx = 72
    ty = (H - (title.height + 28 + tag.height)) // 2
    big, small = sprite("flake", 5), sprite("flake_s", 4)
    drift, capped = sprite("banner_drift", 8), sprite("banner_title_snow", 8)
    lid = Image.open(OUT / "lid_front.png").convert("RGBA")

    mask = Image.new("L", (W // G, H // G), 255)
    for row, cut in enumerate(CORNER):
        for x in range(cut):
            for p in ((x, row), (W // G - 1 - x, row), (x, H // G - 1 - row), (W // G - 1 - x, H // G - 1 - row)):
                mask.putpixel(p, 0)
    mask = mask.resize((W, H), Image.NEAREST)

    frames = []
    for i, f in enumerate(files):
        t = i / FPS
        raw = Image.open(f).convert("RGBA")
        raw.alpha_composite(lid)
        art = raw.crop(crop).resize((S, S), Image.NEAREST)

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

        pic = bg.copy()
        d = ImageDraw.Draw(pic)
        for x, y0, size, k, ph in snow:
            y = (y0 * (H + 16) + k * (H + 16) * t / LEN) % (H + 16) - 12
            xx = x + math.sin(2 * math.pi * t / LEN * k + ph) * 9
            xx, y = int(xx // 4 * 4), int(y // 4 * 4)
            d.rectangle((xx, y, xx + size - 1, y + size - 1), fill=(255, 255, 255) if size > 4 else (255, 222, 226))

        layer = Image.new("RGBA", (W, H))
        layer.paste(art, (ART_X, 0))
        line = Image.new("RGBA", (W, H), look["line"] + (0,))
        line.putalpha(layer.getchannel("A").point(lambda a: 255 if a > 4 else 0).filter(ImageFilter.MaxFilter(11)))
        pic.alpha_composite(line)
        pic.alpha_composite(layer)
        pic.alpha_composite(drift)

        w = 2 * math.pi * t / LEN
        pic.alpha_composite(big, (868, 48 + 4 * round(1.4 * math.sin(w))))
        pic.alpha_composite(big, (1440, 88 + 4 * round(1.4 * math.sin(w + 2.2))))
        for fx, fy, ph in ((300, 56, 0.0), (700, 416, 2.0), (1456, 320, 4.0)):
            tw = (t / LEN * 2 + ph / 6.28) % 1
            if tw < 0.5:
                s = small if 0.12 < tw < 0.38 else sprite("flake_s", 2)
                pic.alpha_composite(s, (fx + (small.width - s.width) // 2, fy + (small.height - s.height) // 2))
        pic.alpha_composite(title, (tx, ty))
        pic.alpha_composite(capped, (tx, ty - 32))
        pic.alpha_composite(tag, (tx + 2, ty + title.height + 28))
        pic.putalpha(mask)
        frames.append(pic)

    ms = [round((i + 1) * 1000 / FPS) - round(i * 1000 / FPS) for i in range(len(frames))]
    frames[0].save(OUT / "banner.webp", save_all=True, append_images=frames[1:], duration=ms, loop=0, lossless=True, quality=80, method=4, exact=True)
    frames[0].save(OUT / "banner.png")
    seq = OUT / "seq_banner"
    seq.mkdir(exist_ok=True)
    for i, f in enumerate(frames):
        f.save(seq / f"{i:03d}.png")
    print("title", title.size, "tag", tag.size, (OUT / "banner.webp").stat().st_size // 1024, "KiB")


main()
