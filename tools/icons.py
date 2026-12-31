#!/usr/bin/env python3
"""Ilova belgisi. logo.png (kvadrat) bo'lsa o'shani, bo'lmasa xabar pufagini ishlatadi."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

MOD, NAME, LETTER = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
RES, FONT = MOD / "src/main/res", str(MOD / "src/main/assets/fonts/rextrabold.ttf")
logo_file = Path(__file__).resolve().parent.parent / "logo.png"
LOGO = Image.open(logo_file).convert("RGBA") if logo_file.exists() else None
N = 864

def glyph(size, scale):
    """Oq xabar pufagi, harf o'rni ochiq; shaffof fon."""
    im = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(im)
    r = N * scale / 2
    c = N / 2
    d.rounded_rectangle((c - r, c - r * .92, c + r, c + r * .62), radius=r * .5, fill=255)
    d.polygon([(c - r * .62, c + r * .5), (c - r * .62, c + r * 1.0), (c - r * .02, c + r * .5)], fill=255)
    if LETTER:
        f = ImageFont.truetype(FONT, int(r * 1.35))
        d.text((c, c - r * .15), LETTER, font=f, fill=0, anchor="mm")
    else:  # harf berilmasa: uch nuqta
        for k in (-1, 0, 1):
            x, y, q = c + k * r * .46, c - r * .15, r * .13
            d.ellipse((x - q, y - q, x + q, y + q), fill=0)
    out = Image.new("RGBA", (N, N), (255, 255, 255, 0))
    out.putalpha(im)
    return out.resize((size, size), Image.LANCZOS)

COLORS = {"": ((47, 124, 255), (18, 40, 140)), "2": ((58, 60, 68), (10, 10, 13)), "3": ((190, 107, 255), (92, 30, 190)),
          "4": ((52, 214, 240), (0, 112, 178)), "5": ((60, 232, 140), (0, 108, 96)), "6": ((255, 205, 84), (201, 112, 8))}
def kind(name):  # icon_3_launcher -> 3
    k = name.split("_")[1] if name.startswith("icon_") else ""
    return k if k in COLORS else ""

def gradient(size, k=""):
    im = Image.new("RGB", (1, 256))
    a, b = COLORS[k]
    for y in range(256): im.putpixel((0, y), tuple(a[i] + (b[i] - a[i]) * y // 255 for i in range(3)))
    return im.resize((size, size)).convert("RGBA")

def shape(im, round_):
    n = im.width
    m = Image.new("L", (n * 4, n * 4), 0)
    d = ImageDraw.Draw(m)
    d.ellipse((0, 0, n * 4 - 1, n * 4 - 1), fill=255) if round_ else d.rounded_rectangle((0, 0, n * 4 - 1, n * 4 - 1), radius=n * .9, fill=255)
    out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    out.paste(im, (0, 0), m.resize(im.size, Image.LANCZOS))
    return out

def full(size, round_=False, k=""):
    im = LOGO.resize((size, size), Image.LANCZOS) if LOGO and not k else Image.alpha_composite(gradient(size, k), glyph(size, .62))
    return shape(im, round_)

def foreground(size, k=""):
    if not LOGO or k: return glyph(size, .42)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    k = size * 72 // 108
    out.paste(LOGO.resize((k, k), Image.LANCZOS), ((size - k) // 2,) * 2)
    return out

for p in sorted(RES.glob("mipmap-*/ic*.png")):
    size = Image.open(p).width
    if "foreground" in p.name: foreground(size, kind(p.name)).save(p)
    elif "background" in p.name: gradient(size, kind(p.name)).save(p)
    elif "launcher" in p.name: full(size, "round" in p.name, kind(p.name)).save(p)
for p in RES.glob("drawable-*/notification.webp"):
    glyph(Image.open(p).width, .86).save(p, lossless=True)
for p in RES.glob("drawable-*/ic_launcher_dr.webp"):
    full(Image.open(p).width, True).save(p, lossless=True)
for p in RES.glob("drawable-*/logo_middle.*"):
    full(Image.open(p).width, True).save(p)

BG = '''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="270" android:startColor="%s" android:endColor="%s" />
</shape>
'''
xmls = [p for p in (RES / "drawable").glob("icon_*.xml") if "_background" in p.name]
assert len(xmls) >= 13, xmls
for p in xmls:
    p.write_text(BG % tuple("#%02X%02X%02X" % c for c in COLORS[kind(p.name)]))
for p in (RES / "mipmap-anydpi-v26").glob("ic_launcher*.xml"):
    s = p.read_text()
    assert "@drawable/icon_plane" in s
    p.write_text(s.replace("@drawable/icon_plane", "@mipmap/icon_foreground"))

hd = RES / "drawable-xxhdpi"
def word(name, px):
    f = ImageFont.truetype(FONT, px)
    l, t, r, b = f.getbbox(NAME)
    im = Image.new("RGBA", (r - l + 6, px + 12), (255, 255, 255, 0))
    ImageDraw.Draw(im).text((3 - l, (px + 12) / 2), NAME, font=f, fill="white", anchor="lm")
    (RES / f"drawable/{name}.xml").unlink()
    im.save(hd / f"{name}.png")
word("telegram_logo", 54)
word("telegram_logo_2", 54)
(RES / "drawable/tg_splash_320.xml").unlink()
s = Image.new("RGBA", (864, 864), (0, 0, 0, 0))
s.alpha_composite(full(420, True), (222, 222))
s.save(hd / "tg_splash_320.png")
