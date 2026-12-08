"""Foreground layer for the adaptive icon (108dp canvas, artwork inside the safe zone)."""
import math
import os

from PIL import Image, ImageDraw

S = 432
CYAN_RGB = (99, 231, 255)
PALE_RGB = (184, 247, 255)


def rgba(rgb, a):
    return (rgb[0], rgb[1], rgb[2], a)


def main():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    k = S / 432.0
    w = max(2, int(9 * k))
    cx, cy = S / 2, S * 0.50

    # orbit ring with ticks
    r = S * 0.24
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=rgba(CYAN_RGB, 220), width=w)
    for i in range(24):
        a = math.radians(i * 15)
        x1 = cx + math.cos(a) * (r + 12 * k)
        y1 = cy + math.sin(a) * (r + 12 * k)
        x2 = cx + math.cos(a) * (r + 26 * k)
        y2 = cy + math.sin(a) * (r + 26 * k)
        d.line([x1, y1, x2, y2], fill=rgba(PALE_RGB, 120), width=max(1, int(4 * k)))

    # deck bars
    for i, bw in enumerate([126 * k, 92 * k, 58 * k]):
        y = cy - 22 * k + i * 26 * k
        d.rounded_rectangle([cx - bw / 2, y, cx + bw / 2, y + 14 * k],
                            radius=int(7 * k), fill=rgba(CYAN_RGB, 240 - i * 45))

    out = r"F:\DeepSeek Harness\workspace\orbitaldeck\res\drawable-nodpi"
    os.makedirs(out, exist_ok=True)
    img.save(os.path.join(out, "ic_launcher_foreground.png"), "PNG")
    print("foreground rendered")


if __name__ == "__main__":
    main()
