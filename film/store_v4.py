"""Google Play listing art, version 4: the 1.2 features up front.

    python film/store_v4.py

Writes film/store/v4/play_screenshot_1.png ... _8.png (1440 x 2560) and play_feature_graphic.png.
Same style as version 3 (heavy one-line headlines, large phones). New in this set: the green verse
card on Today, the share cards (affirmations, 99 Names, surah and dua cards), My cycle and pregnancy.
New frames were captured from the 1.2 build into film/store/frames.
"""

import os

from PIL import Image, ImageDraw

import render
from render import CREAM, EMERALD, GOLD, INTER, TEXT, font
from store import W, H, phone_image
from store_v2 import ROSE, callout, chips, emerald_bg, panorama, put, src
from store_v3 import BIG, BOLD, head

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "store", "v4")
os.makedirs(OUT, exist_ok=True)
N = 8
SUB_LIGHT = (205, 226, 216)

# Where each real card sits in its 1080 x 2424 frame.
CARD_AFFIRMATION = ("affirmations", (170, 340, 910, 1380))
CARD_NAME = ("names", (170, 340, 910, 1400))
CARD_DECK = ("deck", (170, 480, 910, 1540))


def s_today():
    c = emerald_bg()
    y = head(c, [("Made for", CREAM), ("|", CREAM), ("Muslim women", GOLD)],
             sub="Quran, duas, prayer and your cycle.", sub_color=SUB_LIGHT)
    chips(c, ["No ads", "No account", "Free"], y + 30, fg=EMERALD, fill=(250, 247, 240, 235), outline=(250, 247, 240, 0))
    put(c, phone_image(src("mushaf_page", False), 1900, angle=8), W * 0.72, y + 420)
    put(c, phone_image(src("today_new", False), 2120, angle=-5), W * 0.38, y + 200)
    return c


def s_cards(bg):
    c = bg.copy()
    y = head(c, [("Share a card", TEXT), ("|", TEXT), ("every ", TEXT), ("day", EMERALD)],
             sub="Affirmations, duas and the 99 Names.")
    put(c, callout(*CARD_AFFIRMATION, 1.0, radius=34), W * 0.27, y + 560, angle=-9)
    put(c, callout(*CARD_DECK, 1.0, radius=34), W * 0.73, y + 560, angle=9)
    put(c, callout(*CARD_NAME, 1.16, radius=34), W * 0.5, y + 300)
    return c


def s_cycle(bg):
    c = bg.copy()
    y = head(c, [("Your cycle and", TEXT), ("|", TEXT), ("your ", TEXT), ("prayer", ROSE)],
             sub="The rulings of your school.")
    put(c, phone_image(src("cycle"), BIG, angle=-3), W * 0.5, y + 60)
    return c


def s_pregnancy(bg):
    c = bg.copy()
    y = head(c, [("From pregnancy", TEXT), ("|", TEXT), ("to your ", TEXT), ("baby", ROSE)],
             sub="Weeks, kicks and the newborn Sunnah.")
    put(c, phone_image(src("kicks"), 1900, angle=7), W * 0.74, y + 420)
    put(c, phone_image(src("pregnancy"), 2080, angle=-4), W * 0.38, y + 200)
    return c


def s_mushaf(bg):
    c = bg.copy()
    y = head(c, [("The Quran,", TEXT), ("|", TEXT), ("beautifully", EMERALD)], sub="All 604 pages, with a real page turn.")
    put(c, phone_image(src("mushaf_turn", False), BIG, angle=-3), W * 0.5, y + 60)
    return c


def s_listen(bg):
    c = bg.copy()
    y = head(c, [("Listen", EMERALD), (" verse", TEXT), ("|", TEXT), ("by verse", TEXT)],
             sub="17 reciters. Learn it by heart.")
    put(c, phone_image(src("reader"), BIG), W * 0.42, y + 60)
    put(c, callout("reader", (50, 740, 1050, 1340), 1.0), W * 0.6, y + 1150, angle=2)
    return c


def s_prayer(bg):
    c = bg.copy()
    y = head(c, [("Never miss a", TEXT), ("|", TEXT), ("prayer", EMERALD)], sub="Prayer times, Qibla, how to pray.")
    put(c, phone_image(src("qibla", False), 1900, angle=7), W * 0.74, y + 420)
    put(c, phone_image(src("prayer"), 2080, angle=-4), W * 0.38, y + 200)
    put(c, callout("notif", (40, 600, 1050, 880), 1.0, dark=False, radius=48), W * 0.5, y + 10)
    return c


def s_dua(bg):
    c = bg.copy()
    y = head(c, [("A dua for every", TEXT), ("|", TEXT), ("moment", EMERALD)], sub="Each one with its source.")
    put(c, phone_image(src("dua"), BIG, angle=-3), W * 0.5, y + 60)
    put(c, callout("dua", (40, 1890, 500, 1990), 2.0, radius=60), W * 0.64, y + 1500, angle=-2)
    return c


def feature_graphic():
    FW, FH = 2048, 1000
    c = emerald_bg().resize((FW, FH))
    icon = Image.open(render.ICON).convert("RGBA").resize((190, 190), Image.LANCZOS)
    m = Image.new("L", (190, 190), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, 189, 189], 42, fill=255)
    icon.putalpha(m)
    c.alpha_composite(icon, (120, 150))
    d = ImageDraw.Draw(c)
    d.text((120, 380), "Quran for Women", font=font(BOLD, 104), fill=CREAM)
    d.text((120, 560), "Quran, duas, prayer", font=font(BOLD, 66), fill=GOLD)
    d.text((120, 650), "and your cycle", font=font(BOLD, 66), fill=GOLD)
    d.text((120, 780), "No ads. No account.", font=font((INTER, "Medium"), 52), fill=SUB_LIGHT)
    back = phone_image(src("mushaf_page", False), 1100, angle=9)
    c.alpha_composite(back, (int(FW * 0.9 - back.width / 2), 190))
    front = phone_image(src("today_new", False), 1180, angle=-6)
    c.alpha_composite(front, (int(FW * 0.74 - front.width / 2), 120))
    return c.convert("RGB").resize((1024, 500), Image.LANCZOS)


if __name__ == "__main__":
    pano = panorama()
    sl = [pano.crop((W * k, 0, W * (k + 1), H)) for k in range(N)]
    shots = [s_today(), s_cards(sl[1]), s_cycle(sl[2]), s_pregnancy(sl[3]),
             s_mushaf(sl[4]), s_listen(sl[5]), s_prayer(sl[6]), s_dua(sl[7])]
    for i, s in enumerate(shots, start=1):
        s.convert("RGB").save(os.path.join(OUT, f"play_screenshot_{i}.png"), optimize=True)
    feature_graphic().save(os.path.join(OUT, "play_feature_graphic.png"), optimize=True)
    row = Image.new("RGB", (298 * 8, 512), (40, 40, 40))
    for i in range(8):
        row.paste(Image.open(os.path.join(OUT, f"play_screenshot_{i + 1}.png")).resize((288, 512)), (i * 298, 0))
    row.save(os.path.join(OUT, "preview_row.png"))
    print("done")
