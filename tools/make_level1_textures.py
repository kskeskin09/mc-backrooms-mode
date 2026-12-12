"""Generates the 16x16 textures for Level 1 (the parking garage), the white room and the fire door.
Run: python3 tools/make_level1_textures.py"""
import os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures")
BLOCK = os.path.join(ROOT, "block")
ITEM = os.path.join(ROOT, "item")
os.makedirs(BLOCK, exist_ok=True)
os.makedirs(ITEM, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c)


def noisy(base, seed, amount, speck=0.0, speck_f=0.8):
    r = random.Random(seed)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            c = shade(base, 1 + r.uniform(-amount, amount))
            if r.random() < speck:
                c = shade(c, speck_f)
            img.putpixel((x, y), c)
    return img


def save(img, name, folder=BLOCK):
    img.save(os.path.join(folder, name + ".png"))


# dark grey concrete floor, some oil stains
floor = noisy((74, 74, 76), 11, 0.07, 0.10, 0.82)
r = random.Random(12)
for _ in range(3):
    cx, cy = r.randrange(16), r.randrange(16)
    for dx in range(-1, 2):
        for dy in range(-1, 2):
            if r.random() < 0.6:
                x, y = (cx + dx) % 16, (cy + dy) % 16
                floor.putpixel((x, y), shade(floor.getpixel((x, y)), 0.85))
save(floor, "garage_floor")

# plain white road paint, a little worn so the concrete shows through here and there
line = noisy((236, 236, 232), 13, 0.025)
r = random.Random(14)
for _ in range(9):
    x, y = r.randrange(16), r.randrange(16)
    line.putpixel((x, y), (150, 150, 150))
save(line, "garage_line")

# yellow base course of walls and columns
base = noisy((214, 176, 46), 15, 0.05, 0.05, 0.85)
r = random.Random(16)
for x in range(16):
    for y in range(13, 16):  # dirt splashed up from the floor
        if r.random() < 0.25 + (y - 13) * 0.2:
            base.putpixel((x, y), shade(base.getpixel((x, y)), 0.78))
save(base, "garage_wall_base")

# off-white / grey painted concrete above it
wall = noisy((196, 194, 186), 17, 0.04, 0.06, 0.9)
r = random.Random(18)
for _ in range(2):  # faint streaks running down
    x = r.randrange(16)
    for y in range(r.randrange(4), 16):
        if r.random() < 0.7:
            wall.putpixel((x, y), shade(wall.getpixel((x, y)), 0.92))
save(wall, "garage_wall")

# bare concrete ceiling with formwork lines
ceil = noisy((120, 120, 118), 19, 0.06, 0.08, 0.85)
for x in range(16):
    ceil.putpixel((x, 0), shade(ceil.getpixel((x, 0)), 0.8))
save(ceil, "garage_ceiling")


def tube(on):
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15):
                c = (150, 150, 146)  # metal housing, blends with the concrete
            elif y in (5, 6, 9, 10) and 1 < x < 14:
                c = (255, 255, 246) if on else (112, 112, 108)  # two tubes
            elif 0 < y < 15 and 0 < x < 15:
                c = (232, 232, 220) if on else (96, 96, 94)
            img.putpixel((x, y), c)
    return img


save(tube(True), "motion_light_on")
save(tube(False), "motion_light_off")

save(noisy((250, 250, 250), 21, 0.008), "white_room")
save(noisy((255, 255, 255), 22, 0.0), "white_room_light")


# windowless steel fire door: dark red paint, recessed panel, push bar, steel kick plate
RED = (138, 40, 34)


def door_half(top):
    r = random.Random(30 + top)
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            c = shade(RED, 1 + r.uniform(-0.04, 0.04))
            if x in (0, 15):
                c = (72, 72, 74)  # steel frame edge
            elif x in (2, 13) and 1 < y < 15:
                c = shade(RED, 0.82)  # panel edge
            img.putpixel((x, y), c)
    if top:
        for x in range(1, 15):
            img.putpixel((x, 0), (72, 72, 74))
        # little white placard "keep closed" without text, just a sign shape
        for x in range(5, 11):
            for y in range(4, 7):
                img.putpixel((x, y), (226, 226, 220))
        for x in range(6, 10):
            img.putpixel((x, 5), (150, 60, 50))
        # door closer arm shadow
        for x in range(9, 14):
            img.putpixel((x, 1), (60, 60, 60))
    else:
        # horizontal push bar (panic bar)
        for x in range(2, 14):
            img.putpixel((x, 3), (200, 200, 196))
            img.putpixel((x, 4), (150, 150, 146))
        img.putpixel((2, 3), (90, 90, 90))
        img.putpixel((13, 3), (90, 90, 90))
        # brushed steel kick plate
        for x in range(1, 15):
            for y in range(12, 16):
                img.putpixel((x, y), shade((168, 168, 164), 1 + r.uniform(-0.05, 0.05)))
    return img


save(door_half(True), "fire_door_top")
save(door_half(False), "fire_door_bottom")

icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for x in range(4, 12):
    for y in range(0, 16):
        icon.putpixel((x, y), door_half(y < 8).resize((8, 8)).getpixel((x - 4, y % 8)) + (255,))
save(icon, "fire_door", ITEM)

# green emergency exit sign over the door, on the garage wall
sign = wall.copy()
for x in range(2, 14):
    for y in range(5, 12):
        sign.putpixel((x, y), (30, 150, 70))
for x in range(2, 14):
    sign.putpixel((x, 4), (110, 110, 108))
    sign.putpixel((x, 12), (110, 110, 108))
# running figure + arrow in white
for p in [(4, 6), (4, 7), (3, 8), (5, 8), (4, 9), (3, 10), (5, 10), (7, 8), (8, 8), (9, 8), (10, 8), (11, 8), (10, 7), (10, 9)]:
    sign.putpixel(p, (235, 255, 235))
save(sign, "exit_sign")
print("textures written to", os.path.abspath(ROOT))
