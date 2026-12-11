"""Generates the 16x16 pixel-art textures for Level 0 (run: python3 tools/make_textures.py)."""
import os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures/block")
os.makedirs(OUT, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c)


def save(img, name):
    img.save(os.path.join(OUT, name + ".png"))


def wallpaper():
    r = random.Random(1)
    base = (215, 200, 118)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            c = base
            # faint vertical stripes
            if x % 4 == 0:
                c = shade(c, 0.86)
            # the classic small diamond / chevron motif between the stripes
            mx, my = x % 4, y % 6
            if (mx == 2 and my in (1, 3)) or (mx in (1, 3) and my == 2):
                c = shade(base, 1.13)
            # aged, uneven paper
            c = shade(c, 1 + r.uniform(-0.035, 0.035))
            # water stain creeping down from the top
            if y < 3 and r.random() < 0.35 - y * 0.1:
                c = shade(c, 0.88)
            img.putpixel((x, y), c)
    save(img, "yellow_wallpaper")


def carpet():
    r = random.Random(2)
    base = (176, 154, 86)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            f = 1 + r.uniform(-0.09, 0.09)
            # damp darker blotch
            dx, dy = x - 10.5, y - 5.5
            if dx * dx + dy * dy < 9 + r.uniform(-2, 2):
                f *= 0.82
            if (x + y * 3) % 7 == 0:
                f *= 0.94  # fibre texture
            img.putpixel((x, y), shade(base, f))
    save(img, "damp_carpet")


def ceiling():
    r = random.Random(3)
    base = (226, 220, 190)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            c = shade(base, 1 + r.uniform(-0.03, 0.03))
            if x == 0 or y == 0:
                c = (170, 162, 132)  # metal grid of the drop ceiling
            elif r.random() < 0.08:
                c = shade(base, 0.85)  # perforations
            img.putpixel((x, y), c)
    save(img, "ceiling_tile")


def light(on):
    img = Image.new("RGB", (16, 16))
    frame = (190, 186, 170) if on else (150, 147, 138)
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15):
                c = frame
            elif x in (1, 14) or y in (1, 14):
                c = (230, 228, 215) if on else (120, 118, 110)
            else:
                if on:
                    # two bright tubes behind a diffuser
                    tube = y in (4, 5, 10, 11)
                    c = (255, 255, 244) if tube else (246, 244, 226)
                else:
                    tube = y in (4, 5, 10, 11)
                    c = (96, 96, 92) if tube else (128, 126, 118)
            img.putpixel((x, y), c)
    if not on:
        # cracked diffuser
        for x, y in [(5, 7), (6, 8), (7, 8), (8, 9), (9, 9)]:
            img.putpixel((x, y), (70, 70, 66))
    save(img, "fluorescent_light" if on else "broken_fluorescent_light")


def exit_door():
    r = random.Random(4)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            c = shade((92, 92, 88), 1 + r.uniform(-0.06, 0.06))
            if x in (0, 15):
                c = (60, 60, 56)
            img.putpixel((x, y), c)
    # small green exit sign and handle
    for x in range(4, 12):
        for y in range(2, 5):
            img.putpixel((x, y), (40, 170, 70))
    for x in (5, 7, 9):
        img.putpixel((x, 3), (210, 255, 220))
    img.putpixel((12, 9), (200, 190, 120))
    img.putpixel((12, 10), (160, 150, 90))
    save(img, "exit_door")


wallpaper(); carpet(); ceiling(); light(True); light(False); exit_door()
print("textures written to", os.path.abspath(OUT))
