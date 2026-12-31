#!/usr/bin/env python3
"""Generate all Play Store graphics for the TVT Android TV launcher."""
import glob
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = "ALTOMEDIA/play-assets"

BG_TOP = (18, 46, 128)
BG_BOTTOM = (74, 18, 123)
CARD = (12, 18, 38, 255)
BAR = (56, 96, 180, 255)
ACCENT = (120, 180, 250, 255)
TEXT = (255, 255, 255, 255)
SUBTEXT = (150, 190, 255, 255)


def find_font(size, bold=False):
    patterns = [
        "/usr/share/fonts/**/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/**/DejaVuSans.ttf",
        "/usr/share/fonts/**/LiberationSans-Bold.ttf" if bold else "/usr/share/fonts/**/LiberationSans-Regular.ttf",
        "/usr/share/fonts/**/NotoSans-Bold.ttf" if bold else "/usr/share/fonts/**/NotoSans-Regular.ttf",
    ]
    for pattern in patterns:
        matches = sorted(glob.glob(pattern, recursive=True))
        if matches:
            return ImageFont.truetype(matches[0], size)
    return ImageFont.load_default()


def vertical_gradient(size, top, bottom):
    img = Image.new("RGBA", size, (0, 0, 0, 255))
    draw = ImageDraw.Draw(img)
    width, height = size
    for y in range(height):
        t = y / max(height - 1, 1)
        color = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        draw.line(((0, y), (width, y)), fill=color + (255,))
    return img


def radial_glow(img, center, radius, color, alpha=90):
    glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(glow)
    draw.ellipse(
        (
            center[0] - radius,
            center[1] - radius,
            center[0] + radius,
            center[1] + radius,
        ),
        fill=color + (alpha,),
    )
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(radius * 0.35)))


def draw_tv(draw, box, screen_lines=3, accent=ACCENT):
    """Draw a rounded TV body with antenna, screen lines and a play triangle."""
    left, top, right, bottom = box
    radius = max(8, int((right - left) * 0.08))
    draw.rounded_rectangle(box, radius=radius, fill=CARD)
    draw.rounded_rectangle(box, radius=radius, outline=(60, 110, 200, 200), width=3)

    inset = int((right - left) * 0.08)
    for i in range(screen_lines):
        y = top + inset + i * int((bottom - top - 2 * inset) / (screen_lines + 1))
        draw.rounded_rectangle(
            (left + inset, y, right - inset, y + int((bottom - top) * 0.06)),
            radius=6,
            fill=BAR,
        )

    # Antenna
    cx = (left + right) // 2
    draw.line(
        (cx, top, cx - int((right - left) * 0.18), top - int((bottom - top) * 0.28)),
        fill=accent,
        width=6,
    )
    draw.line(
        (cx, top, cx + int((right - left) * 0.18), top - int((bottom - top) * 0.28)),
        fill=accent,
        width=6,
    )

    # Play triangle in the middle
    mid_y = (top + bottom) // 2
    half = int((bottom - top) * 0.13)
    draw.polygon(
        ((cx - half, mid_y - half), (cx + half, mid_y), (cx - half, mid_y + half)),
        fill=TEXT,
    )


# ---------- Play Store icon 512x512 ----------
def build_icon():
    size = 512
    icon = vertical_gradient((size, size), BG_TOP, BG_BOTTOM)

    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((8, 8, size - 9, size - 9), radius=90, fill=255)
    icon.putalpha(mask)

    draw = ImageDraw.Draw(icon)
    draw_tv(draw, (96, 130, 416, 330))
    # Stand
    draw.polygon(((224, 350), (288, 350), (272, 400), (240, 400)), fill=(201, 213, 255, 255))
    draw.rectangle((228, 400, 284, 414), fill=(201, 213, 255, 255))

    icon.save(os.path.join(OUT, "playstore-icon-512.png"))
    print("icon done")


# ---------- Feature graphic 1024x500 ----------
def build_feature_graphic():
    fg = vertical_gradient((1024, 500), (8, 12, 26), (14, 24, 52))
    radial_glow(fg, (512, 250), 350, (30, 80, 180), 80)
    radial_glow(fg, (180, 120), 200, (10, 40, 90), 60)

    draw = ImageDraw.Draw(fg)
    for ox in range(60, 964, 150):
        draw.rounded_rectangle((ox, 350, ox + 130, 440), radius=14, fill=(28, 44, 82, 255))
        draw.rounded_rectangle((ox + 10, 360, ox + 120, 430), radius=8, fill=(10, 16, 34, 255))

    draw_tv(draw, (330, 70, 694, 310), screen_lines=5)

    draw.rounded_rectangle((60, 40, 220, 100), radius=24, fill=BG_TOP + (255,))
    draw.text((140, 70), "TVT", font=find_font(34, bold=True), fill=TEXT, anchor="mm")

    draw.text((512, 336), "TVT", font=find_font(52, bold=True), fill=TEXT, anchor="mm")
    draw.text(
        (512, 386),
        "Launcher Cerdas untuk Android TV Anda",
        font=find_font(26),
        fill=SUBTEXT,
        anchor="mm",
    )

    fg.save(os.path.join(OUT, "feature-graphic-1024x500.png"))
    print("feature graphic done")


# ---------- TV banner 1280x720 ----------
def build_banner():
    banner = vertical_gradient((1280, 720), (8, 12, 26), (16, 30, 64))
    radial_glow(banner, (640, 360), 420, (30, 80, 180), 80)

    draw = ImageDraw.Draw(banner)
    draw.polygon(((0, 220), (1280, 120), (1280, 320), (0, 420)), fill=(20, 36, 80, 90))
    draw.polygon(((0, 560), (1280, 460), (1280, 520), (0, 620)), fill=(16, 28, 64, 70))

    draw.rounded_rectangle((60, 40, 240, 120), radius=28, fill=BG_TOP + (255,))
    draw.text((150, 80), "TVT", font=find_font(40, bold=True), fill=TEXT, anchor="mm")

    draw_tv(draw, (300, 180, 980, 560), screen_lines=7)

    for i in range(5):
        x = 360 + i * 130
        draw.rounded_rectangle((x, 600, x + 96, 696), radius=16, fill=(30, 48, 96, 220))
        draw.ellipse((x + 22, 622, x + 74, 674), fill=BAR)

    draw.text((640, 120), "TVT Launcher", font=find_font(64, bold=True), fill=TEXT, anchor="mm")
    draw.text(
        (640, 165),
        "Navigasi remote control yang mulus",
        font=find_font(30),
        fill=(190, 210, 255, 255),
        anchor="mm",
    )

    banner.save(os.path.join(OUT, "tv-banner-1280x720.png"))
    banner.resize((320, 180), Image.LANCZOS).save(os.path.join(OUT, "tv-banner-320x180.png"))
    print("banner done")


def main():
    os.makedirs(OUT, exist_ok=True)
    build_icon()
    build_feature_graphic()
    build_banner()
    print("ALL ASSETS WRITTEN")


if __name__ == "__main__":
    main()
