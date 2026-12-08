"""Generate 12 hue-bucketed launcher icons (30 degree steps) for activity aliases."""
import math
import os

from PIL import Image, ImageDraw

SIZES = [48, 72, 96, 144, 192]
DIRS = [
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-mdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-hdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xhdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xxhdpi",
    r"F:\DeepSeek Harness\workspace\orbitaldeck\res\mipmap-xxxhdpi",
]


def hsv_rgb(h, s, v):
    h = (h % 360) / 60.0
    i = int(h)
    f = h - i
    p = v * (1 - s)
    q = v * (1 - f * s)
    t = v * (1 - (1 - f) * s)
    table = [(v, t, p), (q, v, p), (p, v, t), (p, q, v), (t, p, v), (v, p, q)]
    r, g, b = table[i % 6]
    return (int(r * 255), int(g * 255), int(b * 255))


def rgba(rgb, a):
    return (rgb[0], rgb[1], rgb[2], a)


def render(size, hue):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    k = size / 432.0
    accent = hsv_rgb(hue, 0.62, 1.0)
    soft = hsv_rgb(hue, 0.22, 1.0)

    plate = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pd = ImageDraw.Draw(plate)
    top = hsv_rgb(hue, 0.62, 0.13)
    bot = hsv_rgb(hue, 0.68, 0.05)
    for y in range(size):
        t = y / max(1, size - 1)
        pd.line([(0, y), (size, y)],
                fill=(int(top[0] * (1 - t) + bot[0] * t),
                      int(top[1] * (1 - t) + bot[1] * t),
                      int(top[2] * (1 - t) + bot[2] * t), 255))
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [0, 0, size - 1, size - 1], radius=int(96 * k), fill=255)
    img.paste(plate, (0, 0), mask)
    d = ImageDraw.Draw(img)

    w = max(2, int(9 * k))
    d.arc([-160 * k, 250 * k, size + 160 * k, size + 520 * k],
          200, 340, fill=rgba(accent, 150), width=w)

    cx, cy, r = size / 2, size * 0.46, size * 0.30
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=rgba(accent, 220), width=w)
    for i in range(24):
        a = math.radians(i * 15)
        d.line([cx + math.cos(a) * (r + 14 * k), cy + math.sin(a) * (r + 14 * k),
                cx + math.cos(a) * (r + 30 * k), cy + math.sin(a) * (r + 30 * k)],
               fill=rgba(soft, 110), width=max(1, int(4 * k)))

    for i, bw in enumerate([150 * k, 110 * k, 70 * k]):
        y = cy - 26 * k + i * 30 * k
        d.rounded_rectangle([cx - bw / 2, y, cx + bw / 2, y + 16 * k],
                            radius=int(8 * k), fill=rgba(accent, 235 - i * 40))

    m, arm = 46 * k, 70 * k
    for (x0, y0, dx, dy) in ((m, m, 1, 1), (size - m, m, -1, 1),
                             (m, size - m, 1, -1), (size - m, size - m, -1, -1)):
        d.line([(x0, y0 + dy * arm), (x0, y0), (x0 + dx * arm, y0)],
               fill=rgba(soft, 200), width=w)
    return img


def main():
    for bucket in range(12):
        hue = bucket * 30
        for folder, size in zip(DIRS, SIZES):
            render(size, hue).save(
                os.path.join(folder, "ic_hue_%02d.png" % bucket), "PNG")
    print("rendered 12 hue buckets x 5 densities")


if __name__ == "__main__":
    main()
