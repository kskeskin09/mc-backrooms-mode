"""Level 0 exit (Kerem 2026-12-18): red spray-painted arrows pointing at the walk-through exit wall and a red
circle around it, open at the bottom (the floor cuts it). Painted over the yellow wallpaper.
Run: python3 tools/make_exit_marks.py
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures/block")


def wall():
    return Image.open(os.path.join(ROOT, "yellow_wallpaper.png")).convert("RGB")


def spray(img, x, y, cover, r):
    """Blend fresh red spray paint into pixel (x, y); cover 0..1 is how much paint landed there."""
    if not (0 <= x < img.width and 0 <= y < img.height) or cover <= 0:
        return
    cover = min(1.0, cover * (0.85 + r.random() * 0.25))
    red = (196 + r.randint(-22, 14), 24 + r.randint(-10, 10), 22 + r.randint(-8, 8))
    old = img.getpixel((x, y))
    img.putpixel((x, y), tuple(int(o * (1 - cover) + c * cover) for o, c in zip(old, red)))


def arrow(dx, dy, seed):
    """One 16x16 arrow pointing along (dx, dy) (image coordinates: y grows downwards)."""
    img = wall()
    r = random.Random(seed)
    n = math.hypot(dx, dy)
    ux, uy = dx / n, dy / n
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - 8, y + 0.5 - 8
            t = px * ux + py * uy          # along the arrow
            s = abs(-px * uy + py * ux)    # sideways
            cover = 0.0
            if -6.2 <= t <= 1.8 and s <= 1.25:
                cover = 1.0 if s <= 0.8 else 0.55
            if 1.0 <= t <= 6.8 and s <= (6.8 - t) * 0.95:
                cover = 1.0 if s <= (6.8 - t) * 0.95 - 0.5 else 0.6
            spray(img, x, y, cover, r)
    # a drip running down from the tail
    tx, ty = int(8 - 5.5 * ux), int(8 - 5.5 * uy)
    for k in range(1, 3 + r.randint(0, 1)):
        spray(img, tx, ty + k + 1, 0.8 - 0.15 * k, r)
    return img


def circle():
    """48x48 picture over a 3x3 patch of wall (columns: left, middle, right; rows: top, middle, bottom).
    The middle column's two lower tiles are the walk-through exit itself and stay blank."""
    img = Image.new("RGB", (48, 48))
    for i in range(3):
        for j in range(3):
            img.paste(wall(), (i * 16, j * 16))
    r = random.Random(77)
    cx, cy, radius = 24.0, 32.0, 20.5
    for y in range(48):
        for x in range(48):
            d = abs(math.hypot(x + 0.5 - cx, y + 0.5 - cy) - radius)
            spray(img, x, y, 1.0 if d <= 1.2 else (0.5 if d <= 1.8 else 0.0), r)
    # a couple of drips under the sides of the ring
    for x in (6, 42):
        for k in range(2, 5):
            spray(img, x, 34 + k, 0.8 - 0.12 * k, r)
    names = {(0, 0): "top_left", (1, 0): "top", (2, 0): "top_right",
             (0, 1): "left", (2, 1): "right", (0, 2): "bottom_left", (2, 2): "bottom_right"}
    for (i, j), name in names.items():
        img.crop((i * 16, j * 16, i * 16 + 16, j * 16 + 16)).save(os.path.join(ROOT, f"exit_mark_circle_{name}.png"))


arrow(1, 0, 1).save(os.path.join(ROOT, "exit_mark_arrow_right.png"))
arrow(-1, 0, 2).save(os.path.join(ROOT, "exit_mark_arrow_left.png"))
arrow(0, 1, 3).save(os.path.join(ROOT, "exit_mark_arrow_down.png"))
arrow(1, 1, 4).save(os.path.join(ROOT, "exit_mark_arrow_down_right.png"))
arrow(-1, 1, 5).save(os.path.join(ROOT, "exit_mark_arrow_down_left.png"))
circle()
print("ok")
