"""Generate every launcher icon the app ships, from code, with Pillow only.

The icons are not committed as PNGs: this script runs in CI before the gradle step and
writes them into app/src/main/res. Run it by hand after changing the artwork:

    python3 scripts/gen_icons.py

Artwork: white rounded ground, four red brackets, a glass lens (barrel, metal bevel,
violet flare, specular highlight, reflection arc) and a red band with "ScanPhoto Lite".
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 1024
RED = (226, 30, 36)
RED_LIGHT = (246, 96, 96)
YELLOW = (255, 198, 26)
GLASS = (8, 9, 16)
BARREL = (16, 16, 20)
BEVEL = (150, 150, 160)
FLARE = (150, 132, 240)
REFLECT = (210, 220, 255)

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/liberation/LiberationSans-BoldItalic.ttf",
    "/usr/share/fonts/truetype/liberation2/LiberationSans-BoldItalic.ttf",
]

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, os.pardir, "app", "src", "main", "res")

LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
FOREGROUND = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

# The adaptive foreground fills this share of its canvas, so no launcher mask clips the band.
FOREGROUND_SCALE = 0.50


def font(size):
    for path in FONT_CANDIDATES:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    raise SystemExit("no usable bold italic font found")


def box(cx, cy, radius):
    return (cx - radius, cy - radius, cx + radius, cy + radius)


def rounded_mask(size, radius_frac=0.225):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size - 1, size - 1), radius=int(size * radius_frac), fill=255
    )
    return mask


def circle_mask(size, cx, cy, radius):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse(box(cx, cy, radius), fill=255)
    return mask


def draw_band(img, size, band_top, arc):
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    points = []
    for i in range(0, size + 1, 3):
        points.append((i, band_top - arc * (1 - abs(2 * i / size - 1))))
    d.polygon(points + [(size, size), (0, size)], fill=RED)
    d.line(points, fill=RED_LIGHT, width=max(2, size // 260))
    img.alpha_composite(layer)


def draw_brackets(img, size):
    d = ImageDraw.Draw(img)
    inset = int(size * 0.100)
    bottom = int(size * 0.205)
    thickness = int(size * 0.066)
    arm = int(size * 0.150)
    bottom_arm = int(size * 0.145)
    r = thickness // 2
    corners = (
        (inset, inset, 1, 1, arm),
        (size - inset, inset, -1, 1, arm),
        (inset, size - bottom, 1, -1, bottom_arm),
        (size - inset, size - bottom, -1, -1, bottom_arm),
    )
    for cx, cy, sx, sy, length in corners:
        d.line([(cx, cy), (cx + sx * length, cy)], fill=RED, width=thickness)
        d.line([(cx, cy), (cx, cy + sy * length)], fill=RED, width=thickness)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=RED)


def draw_lens(img, size, cx, cy, radius):
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)

    # barrel: near-black ring with a lit metal rim on the upper left
    d.ellipse(box(cx, cy, radius), fill=BARREL + (255,))
    rim = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(rim).arc(
        box(cx, cy, radius * 0.93), start=185, end=275,
        fill=(135, 135, 148, 255), width=max(2, int(radius * 0.035))
    )
    layer.alpha_composite(rim.filter(ImageFilter.GaussianBlur(radius * 0.02)))

    # metal bevel: a ring with a bright upper-left half, the way a lens barrel catches light
    bevel = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bevel)
    bd.ellipse(box(cx, cy, radius * 0.815), outline=(96, 96, 106, 255), width=int(radius * 0.055))
    bd.arc(
        box(cx, cy, radius * 0.815), start=175, end=285,
        fill=(232, 232, 244, 255), width=int(radius * 0.055)
    )
    layer.alpha_composite(bevel.filter(ImageFilter.GaussianBlur(radius * 0.008)))

    # the glass well
    glass_r = radius * 0.775
    d.ellipse(box(cx, cy, glass_r), fill=GLASS + (255,))
    inside = circle_mask(size, cx, cy, glass_r)

    # violet flare, up and to the left, only inside the glass
    flare = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    fd = ImageDraw.Draw(flare)
    fd.ellipse(box(cx - radius * 0.18, cy - radius * 0.22, radius * 0.34), fill=FLARE + (215,))
    fd.ellipse(box(cx - radius * 0.18, cy - radius * 0.22, radius * 0.16), fill=(196, 186, 255, 250))
    flare = flare.filter(ImageFilter.GaussianBlur(radius * 0.085))
    flare.putalpha(Image.composite(flare.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(flare)

    # hard specular, upper left
    spec = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(spec).ellipse(
        box(cx - radius * 0.34, cy - radius * 0.40, radius * 0.072), fill=(255, 255, 255, 245)
    )
    spec = spec.filter(ImageFilter.GaussianBlur(radius * 0.016))
    spec.putalpha(Image.composite(spec.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(spec)

    # thin bright reflection arc, lower right
    arc = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(arc).arc(
        box(cx, cy, radius * 0.60), start=8, end=74, fill=REFLECT + (245,),
        width=max(2, int(radius * 0.05))
    )
    arc = arc.filter(ImageFilter.GaussianBlur(radius * 0.014))
    arc.putalpha(Image.composite(arc.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(arc)

    img.alpha_composite(layer)


def draw_brackets(img, size):
    d = ImageDraw.Draw(img)
    inset = int(size * 0.100)
    bottom = int(size * 0.205)
    thickness = int(size * 0.066)
    arm = int(size * 0.150)
    bottom_arm = int(size * 0.145)
    r = thickness // 2
    corners = (
        (inset, inset, 1, 1, arm),
        (size - inset, inset, -1, 1, arm),
        (inset, size - bottom, 1, -1, bottom_arm),
        (size - inset, size - bottom, -1, -1, bottom_arm),
    )
    for cx, cy, sx, sy, length in corners:
        d.line([(cx, cy), (cx + sx * length, cy)], fill=RED, width=thickness)
        d.line([(cx, cy), (cx, cy + sy * length)], fill=RED, width=thickness)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=RED)


def draw_lens(img, size, cx, cy, radius):
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)

    # barrel and metal bevel
    d.ellipse(box(cx, cy, radius), fill=BARREL + (255,))
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse(
        box(cx, cy, radius * 0.82), outline=BEVEL + (255,), width=int(radius * 0.05)
    )
    layer.alpha_composite(glow.filter(ImageFilter.GaussianBlur(radius * 0.012)))

    # the glass well
    glass_r = radius * 0.795
    d.ellipse(box(cx, cy, glass_r), fill=GLASS + (255,))
    inside = circle_mask(size, cx, cy, glass_r)

    # violet flare, up and to the left, only inside the glass
    flare = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(flare).ellipse(
        box(cx - radius * 0.20, cy - radius * 0.24, radius * 0.50), fill=FLARE + (205,)
    )
    flare = flare.filter(ImageFilter.GaussianBlur(radius * 0.16))
    flare.putalpha(Image.composite(flare.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(flare)

    # hard specular, upper left
    spec = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(spec).ellipse(
        box(cx - radius * 0.34, cy - radius * 0.40, radius * 0.105), fill=(255, 255, 255, 235)
    )
    spec = spec.filter(ImageFilter.GaussianBlur(radius * 0.045))
    spec.putalpha(Image.composite(spec.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(spec)

    # thin bright reflection arc, lower right
    arc = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(arc).arc(
        box(cx, cy, radius * 0.63), start=10, end=72, fill=REFLECT + (230,),
        width=max(2, int(radius * 0.055))
    )
    arc = arc.filter(ImageFilter.GaussianBlur(radius * 0.02))
    arc.putalpha(Image.composite(arc.getchannel("A"), Image.new("L", (size, size), 0), inside))
    layer.alpha_composite(arc)

    img.alpha_composite(layer)


def wordmark(img, size, band_top, arc):
    d = ImageDraw.Draw(img)
    target = size * 0.70
    fsize = int(size * 0.150)
    while fsize > 10 and d.textlength("ScanPhoto Lite", font=font(fsize)) > target:
        fsize -= 3
    face = font(fsize)
    text = "ScanPhoto Lite"
    x = (size - d.textlength(text, font=face)) / 2
    y = band_top - arc * 0.55 + (size - band_top) * 0.20
    d.text((x, y), "ScanPhoto", font=face, fill=(255, 255, 255))
    d.text((x + d.textlength("ScanPhoto ", font=face), y), "Lite", font=face, fill=YELLOW)


def compose(size=S):
    art = Image.new("RGBA", (size, size), (255, 255, 255, 255))
    band_top = int(size * 0.880)
    arc = int(size * 0.035)
    draw_band(art, size, band_top, arc)
    draw_brackets(art, size)
    draw_lens(art, size, size / 2, size * 0.375, size * 0.245)
    wordmark(art, size, band_top, arc)
    art.putalpha(rounded_mask(size))
    return art


def foreground(canvas, art):
    side = int(round(canvas * FOREGROUND_SCALE))
    mark = art.resize((side, side), Image.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    out.alpha_composite(mark, ((canvas - side) // 2, (canvas - side) // 2))
    return out


def write(path, image):
    directory = os.path.dirname(path)
    os.makedirs(directory, exist_ok=True)
    image.save(path)
    print("wrote", os.path.relpath(path, RES))


def main():
    art = compose(S)
    for density, px in LEGACY.items():
        legacy = art.resize((px, px), Image.LANCZOS)
        write(os.path.join(RES, "mipmap-" + density, "ic_launcher.png"), legacy)
        write(os.path.join(RES, "mipmap-" + density, "ic_launcher_round.png"), legacy)
    for density, px in FOREGROUND.items():
        write(os.path.join(RES, "mipmap-" + density, "ic_launcher_foreground.png"), foreground(px, art))
    write(os.path.join(RES, "drawable", "ic_launcher_foreground.png"), foreground(432, art))
    write(os.path.join(RES, "drawable-nodpi", "app_icon.png"), art.resize((512, 512), Image.LANCZOS))
    write(os.path.join(RES, "drawable-nodpi", "app_mark.png"), foreground(512, art))
    return 0


if __name__ == "__main__":
    sys.exit(main())
