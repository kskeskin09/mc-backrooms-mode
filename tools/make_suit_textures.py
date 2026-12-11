"""Hazmat suit (armor layers + item icons) and spray-painted wall decals. Run: python3 tools/make_suit_textures.py"""
import os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures")
Y = (232, 196, 40)        # suit yellow
YD = (196, 160, 28)       # seams / shadow
YL = (248, 220, 80)       # highlight
BLK = (28, 28, 30)
GLASS = (70, 96, 104)
RUB = (40, 40, 40)
CLEAR = (0, 0, 0, 0)

TREFOIL = [  # radiation symbol, 8x9: two blades up, one down, dot in the middle
    ".##..##.",
    "###..###",
    "###..###",
    ".#....#.",
    "...##...",
    "...##...",
    "........",
    "..####..",
    ".######.",
]


def mkdirs(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)


def rect(img, x0, y0, x1, y1, c):
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), c + (255,) if len(c) == 3 else c)


def suit_fill(img, x0, y0, x1, y1, r):
    for x in range(x0, x1):
        for y in range(y0, y1):
            c = Y
            v = r.random()
            if v < 0.08:
                c = YD
            elif v < 0.12:
                c = YL
            img.putpixel((x, y), c + (255,))


def box(img, u, v, w, h, d, r):
    """Fill the whole UV area of a cuboid (w x h x d) at texture offset (u, v)."""
    suit_fill(img, u + d, v, u + d + w * 2, v + d, r)            # top + bottom
    suit_fill(img, u, v + d, u + d * 2 + w * 2, v + d + h, r)    # sides


def layer1():
    r = random.Random(10)
    img = Image.new("RGBA", (64, 32), CLEAR)
    # helmet: hood + gas mask (head 8x8x8 at 0,0)
    box(img, 0, 0, 8, 8, 8, r)
    # mask on the front face (8..16, 8..16)
    rect(img, 9, 10, 15, 15, BLK)
    rect(img, 9, 10, 11, 12, GLASS)   # right lens
    rect(img, 13, 10, 15, 12, GLASS)  # left lens
    rect(img, 11, 13, 13, 16, (60, 60, 64))  # filter canister
    img.putpixel((11, 14), (110, 110, 110, 255)); img.putpixel((12, 14), (110, 110, 110, 255))
    # straps on the sides
    for y in (11, 12):
        for x in range(0, 8):
            img.putpixel((x, y), BLK + (255,))
        for x in range(16, 24):
            img.putpixel((x, y), BLK + (255,))
    # chest: body (8x12x4 at 16,16) and arms (4x12x4 at 40,16)
    box(img, 16, 16, 8, 12, 4, r)
    box(img, 40, 16, 4, 12, 4, r)
    # zipper + radiation symbol on the chest front (20..28, 20..32)
    for j, row in enumerate(TREFOIL):
        for i, ch in enumerate(row):
            if ch == "#":
                img.putpixel((20 + i, 21 + j), BLK + (255,))
    # radiation symbol on the back too (32..40, 20..32)
    for j, row in enumerate(TREFOIL):
        for i, ch in enumerate(row):
            if ch == "#":
                img.putpixel((32 + i, 21 + j), BLK + (255,))
    # black gloves: bottom 3 rows of the arms
    rect(img, 40, 29, 56, 32, BLK)
    rect(img, 48, 16, 52, 20, BLK)  # arm bottom face (hands)
    # boots: legs (4x12x4 at 0,16) - only the lower part is painted
    r2 = random.Random(11)
    for x in range(0, 16):
        for y in range(26, 32):
            c = Y if y < 31 else RUB
            if y == 26:
                c = YD
            if r2.random() < 0.06 and y < 31:
                c = YL
            img.putpixel((x, y), c + (255,))
    rect(img, 8, 16, 12, 20, RUB)  # sole
    return img


def layer2():
    r = random.Random(12)
    img = Image.new("RGBA", (64, 32), CLEAR)
    box(img, 0, 16, 4, 12, 4, r)          # legs
    suit_fill(img, 16, 20 + 8, 40, 32, r)  # waist (lower body)
    suit_fill(img, 20, 16, 36, 20, r)      # body top/bottom faces
    # knee seams
    for x in range(0, 16):
        img.putpixel((x, 25), YD + (255,))
    return img


def icon(kind):
    r = random.Random(20 + len(kind))
    img = Image.new("RGBA", (16, 16), CLEAR)
    def p(x, y, c):
        img.putpixel((x, y), c + (255,))
    if kind == "helmet":
        for x in range(3, 13):
            for y in range(2, 14):
                if (x in (3, 12) and y in (2, 13)):
                    continue
                p(x, y, YD if x in (3, 12) or y == 2 else Y)
        for x in range(4, 12):
            for y in range(6, 11):
                p(x, y, BLK)
        for x, y in [(5, 7), (6, 7), (9, 7), (10, 7)]:
            p(x, y, GLASS)
        for x in range(6, 10):
            for y in range(11, 15):
                p(x, y, (60, 60, 64))
    elif kind == "chestplate":
        for x in range(1, 15):
            for y in range(2, 15):
                if y < 7 or 3 <= x <= 12:
                    if 6 <= x <= 9 and y < 4:
                        continue  # neck
                    p(x, y, Y if r.random() > 0.1 else YD)
        for x in range(1, 3):
            for y in range(5, 7):
                p(x, y, BLK)
        for x in range(13, 15):
            for y in range(5, 7):
                p(x, y, BLK)
        for j, row in enumerate(TREFOIL):
            for i, ch in enumerate(row):
                if ch == "#":
                    p(4 + i, 5 + j, BLK)
    elif kind == "leggings":
        for x in range(3, 13):
            for y in range(2, 15):
                if y > 5 and 7 <= x <= 8:
                    continue
                p(x, y, Y if r.random() > 0.1 else YD)
        for x in range(3, 13):
            p(x, 2, YD)
    elif kind == "boots":
        for (x0, x1) in ((2, 7), (9, 14)):
            for x in range(x0, x1):
                for y in range(6, 14):
                    p(x, y, Y if y < 12 else RUB)
            p(x1 - 1, 9, YD)
        for x in range(1, 7):
            p(x, 13, RUB)
        for x in range(9, 15):
            p(x, 13, RUB)
    return img


FONT = {  # 3x5 pixel font
    "S": ["###", "#..", "###", "..#", "###"],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "A": [".#.", "#.#", "###", "#.#", "#.#"],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "O": ["###", "#.#", "#.#", "#.#", "###"],
    "G": ["###", "#..", "#.#", "#.#", "###"],
    "E": ["###", "#..", "##.", "#..", "###"],
    "H": ["#.#", "#.#", "###", "#.#", "#.#"],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    " ": ["...", "...", "...", "...", "..."],
}


def paint(img, x, y, r):
    """Spray paint pixel: dark red with uneven density."""
    c = (140 + r.randint(-20, 15), 22 + r.randint(-8, 8), 14)
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c + (255,))


def decals():
    wall = Image.open(os.path.join(ROOT, "block", "yellow_wallpaper.png")).convert("RGBA")
    r = random.Random(30)
    # text strip 64x16 split in 4 blocks
    strip = Image.new("RGBA", (64, 16))
    for i in range(4):
        strip.paste(wall, (i * 16, 0))
    text = "STAY TOGETHER"
    width = len(text) * 4 - 1
    x = (64 - width) // 2
    for ch in text:
        for j, row in enumerate(FONT[ch]):
            for i, b in enumerate(row):
                if b == "#":
                    paint(strip, x + i, 6 + j, r)
        x += 4
    # a few drips under the letters
    for dx in (14, 40):
        paint(strip, dx, 12, r)
    for i in range(4):
        strip.crop((i * 16, 0, i * 16 + 16, 16)).save(os.path.join(ROOT, "block", f"wall_decal_text_{i}.png"))
    # arrow pointing right
    arrow = wall.copy()
    for xx in range(2, 12):
        for yy in (7, 8):
            paint(arrow, xx, yy, r)
    for k in range(5):
        for yy in range(7 - k, 9 + k):
            paint(arrow, 12 - k + 2, yy, r) if k < 4 else None
    # arrow head
    head = [(10, 4), (11, 5), (12, 6), (13, 7), (13, 8), (12, 9), (11, 10), (10, 11), (11, 4), (12, 5), (13, 6), (14, 7), (14, 8), (13, 9), (12, 10), (11, 11)]
    for (xx, yy) in head:
        paint(arrow, xx, yy, r)
    paint(arrow, 4, 10, r); paint(arrow, 4, 11, r)  # drip
    arrow.save(os.path.join(ROOT, "block", "wall_decal_arrow_right.png"))
    left = wall.copy()
    mirrored = arrow.transpose(Image.FLIP_LEFT_RIGHT)
    left.paste(mirrored, (0, 0))
    left.save(os.path.join(ROOT, "block", "wall_decal_arrow_left.png"))


p = os.path.join(ROOT, "entity/equipment/humanoid/hazmat.png"); mkdirs(p); layer1().save(p)
p = os.path.join(ROOT, "entity/equipment/humanoid_leggings/hazmat.png"); mkdirs(p); layer2().save(p)
for k in ("helmet", "chestplate", "leggings", "boots"):
    p = os.path.join(ROOT, "item", f"hazmat_{k}.png"); mkdirs(p); icon(k).save(p)
decals()
print("ok")
