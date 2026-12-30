#!/usr/bin/env python3
"""Render ikon M-Ping (legacy mipmap + pratinjau) dari geometri yang
sama dengan drawable/ic_launcher_background.xml & ic_launcher_foreground.xml.

Motif: huruf M emas dengan permata zamrud di lekuknya, meteor permata
berekor toska/violet/rose di atasnya, di atas gradien diagonal hitam
zamrud. Kanvas acuan 108x108 (adaptive icon); area yang tampil di
launcher adalah potongan tengah 72x72, jadi ikon legacy/pratinjau
memakai potongan tengah itu agar tampilan sama dengan adaptive icon.
"""
import os

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
PREVIEW = os.path.join(ROOT, "..", "your_files", "Ikon-M-Ping.png")

BG_A = (0x04, 0x10, 0x0B)   # #04100B
BG_B = (0x0A, 0x3D, 0x2C)   # #0A3D2C
GOLD = (0xE7, 0xC4, 0x6A)   # #E7C46A
TEAL = (0x35, 0xD0, 0xBA)   # #35D0BA
VIOLET = (0x9B, 0x7E, 0xDE)  # #9B7EDE
ROSE = (0xE5, 0x6B, 0x9F)   # #E56B9F
CREAM = (0xFF, 0xF7, 0xE0)  # #FFF7E0

SS = 8  # supersampling terhadap koordinat 108


def render_full():
    """Gambar ikon penuh 108x108 (diskala SS) tanpa mask."""
    n = 108 * SS
    yy, xx = np.mgrid[0:n, 0:n]
    t = (xx + yy) / (2 * (n - 1))
    img = np.zeros((n, n, 3), dtype=np.uint8)
    for c in range(3):
        img[:, :, c] = (BG_A[c] + (BG_B[c] - BG_A[c]) * t).astype(np.uint8)
    im = Image.fromarray(img, "RGB").convert("RGBA")
    d = ImageDraw.Draw(im)

    def P(x, y):
        return (x * SS, y * SS)

    def dot(cx, cy, r, color):
        d.ellipse([P(cx - r, cy - r), P(cx + r, cy + r)],
                  fill=color + (255,))

    def line(pts, width, color):
        d.line([P(*q) for q in pts], fill=color + (255,),
               width=int(width * SS), joint="curve")
        for q in pts:
            dot(q[0], q[1], width / 2, color)

    # Ekor meteor permata: tiga garis memudar ke kiri atas.
    line([(72, 28), (50, 18)], 4, TEAL)
    line([(71, 34), (52, 28)], 3, VIOLET)
    line([(73, 39), (58, 36)], 2.5, ROSE)

    # Kepala meteor emas + inti krem terang.
    dot(78, 32, 6.5, GOLD)
    dot(78, 32, 3.2, CREAM)

    # Huruf M emas.
    line([(36, 78), (36, 46), (54, 66), (72, 46), (72, 78)], 7.5, GOLD)

    # Permata zamrud di lekuk M.
    d.polygon([P(54, 59), P(58, 64), P(54, 69), P(50, 64)],
              fill=TEAL + (255,))

    # Bintang kecil krem.
    dot(30, 30, 1.8, CREAM)
    dot(84, 58, 1.5, CREAM)
    dot(26, 58, 1.3, CREAM)
    return im


def main():
    full = render_full()
    # Potongan tengah 72x72 (koordinat 18..90) = yang tampil di launcher.
    crop = full.crop((18 * SS, 18 * SS, 90 * SS, 90 * SS))
    sizes = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, size in sizes.items():
        out_dir = os.path.join(RES, folder)
        os.makedirs(out_dir, exist_ok=True)
        crop.resize((size, size), Image.LANCZOS).save(
            os.path.join(out_dir, "ic_launcher.png"))
        print("mipmap", folder, size)
    os.makedirs(os.path.dirname(PREVIEW), exist_ok=True)
    crop.resize((512, 512), Image.LANCZOS).save(PREVIEW)
    print("preview", PREVIEW)


if __name__ == "__main__":
    main()
