"""Google Play listing art, version 5: jewel and gold, like the app itself.

    python film/store_v5.py

Writes film/store/v5/play_screenshot_1.png ... _8.png (1440 x 2560), play_feature_graphic.png
(1024 x 500) and preview_row.png.

Every shot sits on a deep jewel ground (emerald, midnight, ruby, amethyst, teal, rose) under the same
faint gold star lattice the app draws, with a serif headline whose key word is in gold foil.
All screens and cards are real captures from the app (film/store/frames).
"""

import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import render
from render import INTER, SERIF, font
from store import W, H, phone_image
from store_v2 import callout, put, src

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "store", "v5")
os.makedirs(OUT, exist_ok=True)

CREAM = (250, 244, 230)
SOFT = (226, 218, 200)
GOLD_STOPS = [(138, 106, 43), (233, 207, 143), (184, 145, 63), (243, 226, 176), (156, 122, 52)]

JEWELS = {
    "emerald": ((16, 92, 70), (4, 36, 27), (40, 150, 110)),
    "midnight": ((26, 38, 78), (7, 11, 26), (60, 80, 150)),
    "ruby": ((122, 34, 62), (44, 10, 22), (190, 70, 105)),
    "amethyst": ((80, 54, 120), (28, 18, 48), (130, 95, 185)),
    "teal": ((18, 92, 98), (5, 34, 38), (40, 150, 150)),
    "rose": ((140, 58, 84), (52, 18, 32), (210, 110, 140)),
}

SEMI = (INTER, "SemiBold")
MED = (INTER, "Medium")


# Ground

def gold_gradient(w, h):
    """A gold foil fill: bands of light and deep gold across the diagonal."""
    x = np.linspace(0, 1, w)[None, :]
    y = np.linspace(0, 1, h)[:, None]
    t = (x * 0.8 + y * 0.35) * (len(GOLD_STOPS) - 1) % (len(GOLD_STOPS) - 1)
    i = np.floor(t).astype(int)
    f = (t - i)[..., None]
    stops = np.array(GOLD_STOPS, np.float32)
    rgb = stops[i] * (1 - f) + stops[np.minimum(i + 1, len(GOLD_STOPS) - 1)] * f
    return Image.fromarray(rgb.astype(np.uint8)).convert("RGBA")


def star_points(cx, cy, r, points=8, inner=0.55, rot=0.0):
    pts = []
    for k in range(points * 2):
        a = math.pi * k / points - math.pi / 2 + rot
        rr = r if k % 2 == 0 else r * inner
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


def lattice(w, h, cell, alpha):
    """The khatam: an eight point star in every cell, joined to its neighbours, in fine gold lines."""
    layer = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(layer)
    r = cell * 0.36
    for gy in range(-1, int(h / cell) + 2):
        for gx in range(-1, int(w / cell) + 2):
            cx, cy = gx * cell + (cell / 2 if gy % 2 else 0), gy * cell * 0.87
            pts = star_points(cx, cy, r, 8, 0.62)
            d.line(pts + [pts[0]], fill=alpha, width=2)
            for k in range(0, 16, 4):
                a = math.pi * k / 8 - math.pi / 2
                x1, y1 = cx + r * math.cos(a), cy + r * math.sin(a)
                x2, y2 = cx + (cell * 0.5) * math.cos(a), cy + (cell * 0.5) * math.sin(a)
                d.line([(x1, y1), (x2, y2)], fill=int(alpha * 0.8), width=2)
    gold = Image.new("RGBA", (w, h), (226, 194, 125, 255))
    gold.putalpha(layer)
    return gold


def jewel(name, w=W, h=H, glow_y=0.62):
    top, bottom, glow = JEWELS[name]
    t = np.linspace(0, 1, h, dtype=np.float32)[:, None, None]
    g = np.array(top, np.float32) * (1 - t) + np.array(bottom, np.float32) * t
    g = np.repeat(g, w, axis=1)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    dist = np.sqrt(((xx - w * 0.5) / (w * 0.75)) ** 2 + ((yy - h * glow_y) / (h * 0.42)) ** 2)
    a = np.clip(1 - dist, 0, 1)[..., None] ** 1.6 * 0.55
    g = g * (1 - a) + np.array(glow, np.float32) * a
    # A gentle vignette keeps the eye in the middle.
    v = np.clip(np.sqrt(((xx - w / 2) / (w * 0.7)) ** 2 + ((yy - h / 2) / (h * 0.7)) ** 2) - 0.55, 0, 1)[..., None]
    g = g * (1 - v * 0.55)
    img = Image.fromarray(np.clip(g, 0, 255).astype(np.uint8)).convert("RGBA")
    img.alpha_composite(lattice(w, h, int(w * 0.16), 34))
    return img


# Type

def text_width(txt, f):
    return ImageDraw.Draw(Image.new("L", (4, 4))).textlength(txt, font=f)


def draw_words(canvas, words, cx, y, f):
    """One centred line of (text, gold?) words. Gold words are filled with foil, the rest with cream."""
    space = text_width(" ", f)
    widths = [text_width(t, f) for t, _ in words]
    total = sum(widths) + space * (len(words) - 1)
    x = cx - total / 2
    asc, desc = f.getmetrics()
    for (t, gold), wdt in zip(words, widths):
        if gold:
            m = Image.new("L", (int(wdt) + 20, asc + desc + 20), 0)
            ImageDraw.Draw(m).text((10, 10), t, font=f, fill=255)
            g = gold_gradient(m.width, m.height)
            g.putalpha(m)
            # A whisper of glow under the gold.
            glow = Image.new("RGBA", m.size, (243, 226, 176, 0))
            glow.putalpha(m.filter(ImageFilter.GaussianBlur(14)).point(lambda p: int(p * 0.35)))
            canvas.alpha_composite(glow, (int(x - 10), int(y - 10)))
            canvas.alpha_composite(g, (int(x - 10), int(y - 10)))
        else:
            ImageDraw.Draw(canvas).text((x, y), t, font=f, fill=CREAM)
        x += wdt + space
    return y + asc + desc


def eyebrow(canvas, label, y):
    f = font(SEMI, 40)
    spaced = "  ".join(label.upper())
    wdt = text_width(spaced, f)
    d = ImageDraw.Draw(canvas)
    d.text((W / 2 - wdt / 2, y), spaced, font=f, fill=(226, 194, 125))
    cy = y + 24
    for side in (-1, 1):
        x0 = W / 2 + side * (wdt / 2 + 40)
        x1 = x0 + side * 120
        d.line([(x0, cy), (x1, cy)], fill=(226, 194, 125), width=3)
        d.polygon(star_points(x1 + side * 18, cy, 12, 8, 0.5), fill=(226, 194, 125))
    return y + 70


def headline(canvas, label, lines, sub=None, y=150):
    """Label, then the headline lines of (text, gold?) words, then one short line under it."""
    y = eyebrow(canvas, label, y) + 30
    f = font(SERIF, 178)
    for line in lines:
        y = draw_words(canvas, line, W / 2, y, f) - 26
    if sub:
        fs = font(MED, 58)
        wdt = text_width(sub, fs)
        ImageDraw.Draw(canvas).text((W / 2 - wdt / 2, y + 40), sub, font=fs, fill=SOFT)
        y += 40 + 70
    return y


# Pieces

def halo(canvas, cx, cy, r, color=(243, 226, 176), strength=70):
    """A soft round glow. Drawn with room around it so the blur never meets the edge of its layer."""
    pad = int(r * 0.8)
    size = int(r * 2 + pad * 2)
    m = Image.new("L", (size, size), 0)
    ImageDraw.Draw(m).ellipse([pad, pad, pad + 2 * r, pad + 2 * r], fill=strength)
    m = m.filter(ImageFilter.GaussianBlur(r * 0.4))
    layer = Image.new("RGBA", m.size, color + (0,))
    layer.putalpha(m)
    canvas.alpha_composite(layer, (int(cx - r - pad), int(cy - r - pad)))


def card(name, box, scale, radius=34):
    """A real card from a frame, with no white border: the card's own edge sits on the jewel."""
    return callout(name, box, scale, radius=radius, border=0)


def pill_row(canvas, labels, y):
    f = font(SEMI, 46)
    widths = [text_width(t, f) + 90 for t in labels]
    total = sum(widths) + 28 * (len(labels) - 1)
    x = W / 2 - total / 2
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for t, wdt in zip(labels, widths):
        d.rounded_rectangle([x, y, x + wdt, y + 96], 48, outline=(226, 194, 125, 255), width=3, fill=(255, 255, 255, 22))
        d.text((x + 45, y + 22), t, font=f, fill=CREAM + (255,))
        x += wdt + 28
    canvas.alpha_composite(layer)
    return y + 96


CARD_AFFIRMATION = ("affirmations", (170, 340, 910, 1380))
CARD_NAME = ("names", (170, 340, 910, 1400))
CARD_DECK = ("deck", (170, 480, 910, 1540))


# Shots

def s1():
    c = jewel("emerald")
    y = headline(c, "Quran for Women", [[("The", False), ("Quran", True)], [("made", False), ("for", False), ("you", True)]])
    pill_row(c, ["No ads", "No account", "Free"], y + 50)
    halo(c, W * 0.5, y + 1300, 900)
    put(c, phone_image(src("mushaf_page", False), 1820, angle=9), W * 0.75, y + 470)
    put(c, phone_image(src("today_new", False), 2060, angle=-5), W * 0.38, y + 240)
    return c


def s2():
    c = jewel("midnight", glow_y=0.68)
    y = headline(c, "Share cards", [[("A", False), ("card", False), ("for", False)], [("every", False), ("day", True)]],
                 sub="Affirmations, duas and the 99 Names.")
    halo(c, W * 0.5, y + 900, 820)
    put(c, card(*CARD_AFFIRMATION, 0.98), W * 0.25, y + 400, angle=-10)
    put(c, card(*CARD_DECK, 0.98), W * 0.75, y + 400, angle=10)
    put(c, card(*CARD_NAME, 1.14), W * 0.5, y + 150)
    return c


def s3():
    c = jewel("ruby")
    y = headline(c, "My cycle", [[("Your", False), ("period,", False)], [("your", False), ("prayer", True)]],
                 sub="The rulings of your school.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("cycle"), 2160, angle=-3), W * 0.5, y + 40)
    return c


def s4():
    c = jewel("amethyst")
    y = headline(c, "Pregnancy and baby", [[("Every", False), ("week,", False)], [("every", False), ("kick", True)]],
                 sub="And the Sunnah for your newborn.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("kicks"), 1820, angle=8), W * 0.74, y + 360)
    put(c, phone_image(src("pregnancy"), 2040, angle=-4), W * 0.38, y + 140)
    return c


def s5():
    c = jewel("emerald", glow_y=0.7)
    y = headline(c, "The Mushaf", [[("All", False), ("604", False), ("pages,", False)], [("beautifully", True)]],
                 sub="With a real page turn.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("mushaf_turn", False), 2160, angle=-3), W * 0.5, y + 40)
    return c


def s6():
    c = jewel("teal")
    y = headline(c, "Recitation", [[("17", False), ("reciters,", False)], [("verse", True), ("by", False), ("verse", True)]],
                 sub="Listen, repeat, learn it by heart.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("reader"), 2120), W * 0.42, y + 40)
    put(c, callout("reader", (50, 740, 1050, 1340), 1.0, radius=40, border=0), W * 0.6, y + 1130, angle=2)
    return c


def s7():
    c = jewel("midnight")
    # A sprinkle of stars for the night sky.
    d = ImageDraw.Draw(c)
    rnd = np.random.default_rng(7)
    for _ in range(140):
        x, y0 = rnd.uniform(0, W), rnd.uniform(0, H * 0.55)
        r = rnd.uniform(1.5, 4)
        d.ellipse([x - r, y0 - r, x + r, y0 + r], fill=(255, 255, 255, int(rnd.uniform(60, 200))))
    y = headline(c, "Prayer", [[("Never", False), ("miss", False)], [("a", False), ("prayer", True)]],
                 sub="Times, Qibla, and how to pray.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("qibla", False), 1820, angle=7), W * 0.74, y + 420)
    put(c, phone_image(src("prayer"), 2020, angle=-4), W * 0.38, y + 200)
    put(c, callout("notif", (40, 600, 1050, 880), 1.0, dark=False, radius=48, border=0), W * 0.5, y + 10)
    return c


def s8():
    c = jewel("rose")
    y = headline(c, "Duas", [[("A", False), ("dua", False), ("for", False)], [("every", False), ("moment", True)]],
                 sub="Each one with its source.")
    halo(c, W * 0.5, y + 1100, 820)
    put(c, phone_image(src("dua"), 2160, angle=-3), W * 0.5, y + 40)
    return c


def feature_graphic():
    FW, FH = 2048, 1000
    c = jewel("emerald", FW, FH, glow_y=0.5)
    halo(c, FW * 0.74, FH * 0.55, 560, strength=90)
    # The three cards, fanned, on the right.
    for (spec, scale, cx, top, angle) in (
        (CARD_AFFIRMATION, 0.62, FW * 0.60, 150, -11),
        (CARD_DECK, 0.62, FW * 0.89, 150, 11),
        (CARD_NAME, 0.72, FW * 0.745, 60, 0),
    ):
        put(c, card(*spec, scale, radius=30), cx, top, angle=angle)
    icon = Image.open(render.ICON).convert("RGBA").resize((150, 150), Image.LANCZOS)
    m = Image.new("L", (150, 150), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, 149, 149], 34, fill=255)
    icon.putalpha(m)
    c.alpha_composite(icon, (120, 170))
    d = ImageDraw.Draw(c)
    d.text((118, 345), "Quran for", font=font(SERIF, 150), fill=CREAM)
    draw_words(c, [("Women", True)], 118 + text_width("Women", font(SERIF, 150)) / 2, 495, font(SERIF, 150))
    d.text((122, 700), "Quran, duas, prayer and your cycle", font=font(MED, 46), fill=SOFT)
    d.text((122, 770), "No ads. No account.", font=font(SEMI, 46), fill=(226, 194, 125))
    return c.convert("RGB").resize((1024, 500), Image.LANCZOS)


if __name__ == "__main__":
    shots = [s1(), s2(), s3(), s4(), s5(), s6(), s7(), s8()]
    for i, s in enumerate(shots, start=1):
        s.convert("RGB").save(os.path.join(OUT, f"play_screenshot_{i}.png"), optimize=True)
    feature_graphic().save(os.path.join(OUT, "play_feature_graphic.png"), optimize=True)
    row = Image.new("RGB", (298 * 8, 512), (20, 20, 20))
    for i in range(8):
        row.paste(Image.open(os.path.join(OUT, f"play_screenshot_{i + 1}.png")).resize((288, 512)), (i * 298, 0))
    row.save(os.path.join(OUT, "preview_row.png"))
    print("done")
