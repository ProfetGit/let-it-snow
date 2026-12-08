#!/usr/bin/env python3
"""1536x512 banner from the icon's globe frames -> out/banner.webp (60 fps loop) and out/banner.png."""
import math
import random
from pathlib import Path

from PIL import Image, ImageFilter

HERE = Path(__file__).parent
OUT, SPR, FRAMES = HERE / "out", HERE / "sprites", HERE / "frames"
W, H, FPS, LEN = 1536, 512, 60, 4.0
RAMP = [(30, (178, 42, 50)), (50, (148, 29, 42)), (999, (116, 20, 36))]
SHADOW, LINE = (78, 10, 28), (40, 8, 20)


def scale(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def outline(layer, px):
    solid = layer.getchannel("A").point(lambda a: 255 if a > 4 else 0)
    line = Image.new("RGBA", layer.size, LINE + (0,))
    line.putalpha(solid.filter(ImageFilter.MaxFilter(px)))
    return line


def snowed(title):
    """Snow settled on the top of every letter, in the lettering's own pixels."""
    pad = 3
    out = Image.new("RGBA", (title.width, title.height + pad))
    out.paste(title, (0, pad))
    a, o = title.getchannel("A").load(), out.load()
    rnd = random.Random(5)
    for x in range(title.width):
        for y in range(title.height - 4):
            # an exposed top: solid here, empty above
            if a[x, y] and (y == 0 or not a[x, y - 1]):
                top = y + pad
                deep = 2 if (x // 3) % 2 == 0 else 1
                for d in range(1, deep + 1):
                    o[x, top - d] = (255, 255, 255, 255)
                o[x, top] = (234, 243, 255, 255)
                if rnd.random() < 0.3:
                    o[x, top + 1] = (191, 214, 245, 255)
    return out


def main():
    files = sorted(FRAMES.glob("f_*.png"))
    assert len(files) == int(FPS * LEN)
    lid = Image.open(OUT / "lid_front.png").convert("RGBA")
    first = Image.open(files[0]).convert("RGBA")
    box = first.getchannel("A").point(lambda a: 255 if a > 4 else 0).getbbox()
    art_h = 448
    art_w = round((box[2] - box[0]) * art_h / (box[3] - box[1]))
    gx, gy = 88, 28

    small = Image.new("RGBA", (W // 8, H // 8))
    px = small.load()
    cx, cy = (gx + art_w / 2) / 8, (gy + art_h / 2) / 8
    for y in range(small.height):
        for x in range(small.width):
            d = math.hypot(x - cx, y - cy)
            px[x, y] = next(c for r, c in RAMP if d < r) + (255,)
    for y in range(small.height):
        for x in range(small.width):
            if ((x - cx) / (art_w / 16 + 4)) ** 2 + ((y - (gy + art_h - 28) / 8) / 5.5) ** 2 < 1:
                px[x, y] = SHADOW + (255,)
    bg = scale(small, 8)

    title = snowed(Image.open(SPR / "banner_title.png").convert("RGBA"))
    tag = Image.open(SPR / "banner_tagline.png").convert("RGBA")
    left = gx + art_w + 52
    room = W - left - 44
    tk = room // title.width
    sk = max(3, min(tk - 3, room // tag.width))
    title, tag = scale(title, tk), scale(tag, sk)
    block = title.height + 40 + tag.height
    tx, ty = left + (room - title.width) // 2, (H - block) // 2
    sx, sy = left + (room - tag.width) // 2, ty + title.height + 40
    text = Image.new("RGBA", (W, H))
    text.alpha_composite(title, (tx, ty))
    text.alpha_composite(tag, (sx, sy))
    text_line = outline(text, 2 * 7 + 1)

    rnd = random.Random(23)
    snow = [(rnd.random() * W, rnd.random(), rnd.choice((4, 4, 4, 8)), rnd.choice((1, 1, 2)), rnd.random() * 6.28) for _ in range(90)]
    big = scale(Image.open(SPR / "flake.png").convert("RGBA"), 5)

    # pixel-stepped rounded corners
    mask = Image.new("L", (W // 8, H // 8), 255)
    m = mask.load()
    for x, y in [(0, 0), (1, 0), (2, 0), (0, 1), (0, 2)]:
        for X in (x, mask.width - 1 - x):
            for Y in (y, mask.height - 1 - y):
                m[X, Y] = 0
    mask = mask.resize((W, H), Image.NEAREST)

    frames = []
    for i, f in enumerate(files):
        t = i / FPS
        raw = Image.open(f).convert("RGBA")
        raw.alpha_composite(lid)
        art = raw.crop(box).resize((art_w, art_h), Image.NEAREST)
        layer = Image.new("RGBA", (W, H))
        layer.paste(art, (gx, gy))
        pic = bg.copy()
        flakes = Image.new("RGBA", (W, H))
        fp = flakes.load()
        for x, y0, size, k, ph in snow:
            y = (y0 * (H + 16) + k * (H + 16) * t / LEN) % (H + 16) - 12
            xx = x + math.sin(2 * math.pi * t / LEN * k + ph) * 9
            xx, y = int(xx // 4 * 4), int(y // 4 * 4)
            col = (255, 255, 255, 255) if size > 4 else (232, 196, 204, 255)
            flakes.paste(col, (xx, y, xx + size, y + size))
        pic.alpha_composite(flakes)
        pic.alpha_composite(outline(layer, 11))
        pic.alpha_composite(layer)
        pic.alpha_composite(text_line)

        words = text.copy()
        u = (t - 2.95) / 0.9  # the same glint as the gold on the stand, carried on across the title
        if 0 < u < 1:
            a = words.load()
            pos = left - 80 + u * (room + 240)
            for y in range(ty, ty + title.height):
                x0 = int((pos - y * 0.6) // tk * tk)
                for x in range(max(0, x0), min(W, x0 + tk * 5)):
                    r, g, b, al = a[x, y]
                    if al and r > 170 and r - b > 55:
                        k = 0.85 if tk <= x - x0 < tk * 4 else 0.45
                        a[x, y] = (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (235 - b) * k), al)
        pic.alpha_composite(words)
        w = 2 * math.pi * t / LEN
        pic.alpha_composite(big, (28, 36 + 4 * round(1.4 * math.sin(w))))
        pic.alpha_composite(big, (W - 92, 28 + 4 * round(1.4 * math.sin(w + 2.2))))
        pic.alpha_composite(big, (W - 160, H - 96 + 4 * round(1.4 * math.sin(w + 4.1))))
        pic.putalpha(mask)
        frames.append(pic)

    ms = [round((i + 1) * 1000 / FPS) - round(i * 1000 / FPS) for i in range(len(frames))]
    frames[0].save(OUT / "banner.webp", save_all=True, append_images=frames[1:], duration=ms, loop=0, lossless=True, quality=80, method=4)
    frames[0].save(OUT / "banner.png")
    seq = OUT / "seq_banner"
    seq.mkdir(exist_ok=True)
    for i, f in enumerate(frames):
        f.convert("RGB").save(seq / f"{i:03d}.png")
    print("title x", tk, "tagline x", sk, (OUT / "banner.webp").stat().st_size // 1024, "KiB")


main()
