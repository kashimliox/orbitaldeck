"""App launcher icon for OrbitalDeck: cut-corner HUD plate with a deck silhouette."""
import math
import os

from PIL import Image, ImageDraw

S = 432  # 144dp at xxxhdpi
CYAN_RGB = (99, 231, 255)
PALE_RGB = (184, 247, 255)


def rgba(rgb, a):
    return (rgb[0], rgb[1], rgb[2], a)
INK = (4, 14, 20, 255)
BG_TOP = (7, 26, 34, 255)
BG_BOT = (2, 9, 13, 255)

OUT_DIRS = [
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-mdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-hdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xhdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xxhdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xxxhdpi",
]
SIZES = [48, 72, 96, 144, 192]


def render(size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    k = size / 432.0

    # vertical gradient background inside a rounded plate
    plate = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pd = ImageDraw.Draw(plate)
    for y in range(size):
        t = y / max(1, size - 1)
        r = int(BG_TOP[0] * (1 - t) + BG_BOT[0] * t)
        g = int(BG_TOP[1] * (1 - t) + BG_BOT[1] * t)
        b = int(BG_TOP[2] * (1 - t) + BG_BOT[2] * t)
        pd.line([(0, y), (size, y)], fill=(r, g, b, 255))
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(96 * k), fill=255)
    img.paste(plate, (0, 0), mask)
    d = ImageDraw.Draw(img)

    w = max(2, int(9 * k))

    # horizon arc (planet rim)
    arc_box = [-160 * k, 250 * k, size + 160 * k, size + 520 * k]
    d.arc(arc_box, 200, 340, fill=rgba(CYAN_RGB, 150), width=w)
    d.arc([arc_box[0] + 18 * k, arc_box[1] + 18 * k,
           arc_box[2] - 18 * k, arc_box[3] - 18 * k], 200, 340, fill=rgba(PALE_RGB, 80), width=max(1, w // 2))

    # orbit ring
    cx, cy, r = size / 2, size * 0.46, size * 0.30
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=rgba(CYAN_RGB, 210), width=w)
    for i in range(24):
        a = math.radians(i * 15)
        x1 = cx + math.cos(a) * (r + 14 * k)
        y1 = cy + math.sin(a) * (r + 14 * k)
        x2 = cx + math.cos(a) * (r + 30 * k)
        y2 = cy + math.sin(a) * (r + 30 * k)
        d.line([x1, y1, x2, y2], fill=rgba(PALE_RGB, 110), width=max(1, int(4 * k)))

    # deck glyph: three stacked bars of decreasing width
    bar_w = [150 * k, 110 * k, 70 * k]
    for i, bw in enumerate(bar_w):
        y = cy - 26 * k + i * 30 * k
        d.rounded_rectangle([cx - bw / 2, y, cx + bw / 2, y + 16 * k],
                            radius=int(8 * k), fill=rgba(CYAN_RGB, 235 - i * 40))

    # corner brackets
    m, arm = 46 * k, 70 * k
    for (x0, y0, dx, dy) in ((m, m, 1, 1), (size - m, m, -1, 1),
                             (m, size - m, 1, -1), (size - m, size - m, -1, -1)):
        d.line([(x0, y0 + dy * arm), (x0, y0), (x0 + dx * arm, y0)],
               fill=rgba(PALE_RGB, 200), width=w)

    return img


def main():
    for d, size in zip(OUT_DIRS, SIZES):
        os.makedirs(d, exist_ok=True)
        img = render(size)
        img.save(os.path.join(d, "ic_launcher.png"), "PNG")
    print("rendered", len(SIZES), "sizes")


if __name__ == "__main__":
    main()
