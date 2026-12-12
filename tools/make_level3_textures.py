"""Generates the Level 3 (shelter) textures: tunnel blocks, ceiling tubes and the Weeping's 64x64 skin.
Run: python3 tools/make_level3_textures.py"""
import os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms/textures")
BLOCK = os.path.join(ROOT, "block")
ENTITY = os.path.join(ROOT, "entity")
os.makedirs(BLOCK, exist_ok=True)
os.makedirs(ENTITY, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c)


def noisy(base, seed, amount, speck=0.0, speck_f=0.8, size=16):
    r = random.Random(seed)
    img = Image.new("RGB", (size, size))
    for x in range(size):
        for y in range(size):
            c = shade(base, 1 + r.uniform(-amount, amount))
            if r.random() < speck:
                c = shade(c, speck_f)
            img.putpixel((x, y), c)
    return img


def save(img, name, folder=BLOCK):
    img.save(os.path.join(folder, name + ".png"))


# grey concrete floor, worn, a few cracks
floor = noisy((112, 112, 108), 31, 0.06, 0.08, 0.85)
r = random.Random(32)
x, y = r.randrange(16), r.randrange(16)
for _ in range(9):
    floor.putpixel((x % 16, y % 16), shade(floor.getpixel((x % 16, y % 16)), 0.7))
    x += r.choice([0, 1])
    y += r.choice([1, 1, 0])
save(floor, "bunker_floor")

# dark green painted concrete (lower wall), chipped here and there
low = noisy((46, 74, 52), 33, 0.05, 0.06, 0.85)
r = random.Random(34)
for _ in range(5):
    cx, cy = r.randrange(16), r.randrange(16)
    low.putpixel((cx, cy), (128, 128, 120))
# a darker band at the top: the edge of the paint
for x in range(16):
    low.putpixel((x, 0), shade(low.getpixel((x, 0)), 0.75))
save(low, "bunker_wall")

# dirty white painted concrete (upper wall), water stains running down
high = noisy((206, 204, 190), 35, 0.04, 0.05, 0.9)
r = random.Random(36)
for _ in range(2):
    x = r.randrange(16)
    for y in range(r.randrange(4, 16)):
        high.putpixel((x, y), shade(high.getpixel((x, y)), 0.88))
save(high, "bunker_wall_upper")

# rough grey ceiling
ceiling = noisy((92, 92, 90), 37, 0.07, 0.1, 0.8)
save(ceiling, "bunker_ceiling")


def tube(lit, middle):
    img = Image.new("RGB", (16, 16))
    for x in range(16):
        for y in range(16):
            if y < 2 or y > 13:
                c = (150, 150, 146)  # metal housing
            elif 4 <= y <= 11:
                if lit:
                    c = (250, 250, 236) if 5 <= y <= 10 else (232, 232, 214)
                else:
                    c = (118, 120, 116) if 5 <= y <= 10 else (104, 104, 100)
            else:
                c = (196, 196, 190) if lit else (96, 96, 92)
            img.putpixel((x, y), c)
    return img


save(tube(True, True), "bunker_light_on")
save(tube(False, True), "bunker_light_off")

# ---------------------------------------------------------------- the Weeping, 64x64 humanoid (zombie/player layout)
W = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
r = random.Random(41)


def fill(x0, y0, w, h, base, amount=0.08, seed=0):
    rr = random.Random(seed)
    for x in range(x0, x0 + w):
        for y in range(y0, y0 + h):
            W.putpixel((x, y), shade(base, 1 + rr.uniform(-amount, amount)) + (255,))


STONE = (122, 122, 118)
ROBE = (88, 88, 86)
SKIN = (140, 138, 132)
MASK = (232, 228, 220)

# head: 8x8x8 at (0,0): top (8,0) bottom (16,0); right (0,8) front (8,8) left (16,8) back (24,8)
fill(0, 0, 32, 16, STONE, 0.1, 1)
# hair-like weathered stone on top/back
fill(8, 0, 8, 8, shade(STONE, 0.85), 0.12, 2)
fill(24, 8, 8, 8, shade(STONE, 0.85), 0.12, 3)
# the mask on the front face
fill(8, 8, 8, 8, MASK, 0.03, 4)
for (x, y) in [(9, 11), (10, 11), (9, 12), (10, 12), (13, 11), (14, 11), (13, 12), (14, 12)]:
    W.putpixel((x, y), (12, 10, 12, 255))  # hollow eyes
# tear stains running down from the eyes
for x0 in (10, 13):
    for y in range(13, 16):
        W.putpixel((x0 + (1 if y == 15 and x0 == 13 else 0), y), (70, 64, 66, 255))
# mouth slit
for x in range(11, 13):
    W.putpixel((x, 14), (60, 56, 58, 255))
# mask edge: a thin line at the sides
for y in range(8, 16):
    W.putpixel((8, y), shade(MASK, 0.85) + (255,))
    W.putpixel((15, y), shade(MASK, 0.85) + (255,))

# body (16,16) 24x16 region: top(20,16) bottom(28,16) right(16,20) front(20,20) left(28,20) back(32,20)
fill(16, 16, 24, 16, ROBE, 0.12, 5)
# folds on the robe
for x in (21, 24, 26, 33, 36):
    for y in range(20, 32):
        W.putpixel((x, y), shade(ROBE, 0.78) + (255,))

# right arm (40,16) 16x16, left arm (32,48)
fill(40, 16, 16, 16, SKIN, 0.1, 6)
fill(32, 48, 16, 16, SKIN, 0.1, 7)
# sleeves: upper part robe
for (ax, ay) in [(40, 20), (32, 52)]:
    fill(ax, ay, 16, 5, ROBE, 0.1, 8)
# long fingers at the hand end (bottom faces)
for (bx, by) in [(48, 16), (40, 48)]:
    fill(bx, by, 4, 4, shade(SKIN, 0.8), 0.1, 9)

# right leg (0,16), left leg (16,48): long robe all the way down
fill(0, 16, 16, 16, ROBE, 0.12, 10)
fill(16, 48, 16, 16, ROBE, 0.12, 11)
for (lx, ly) in [(0, 20), (16, 52)]:
    for x in range(lx, lx + 16, 3):
        for y in range(ly, ly + 12):
            W.putpixel((x, y), shade(ROBE, 0.8) + (255,))
# ragged hem
for (lx, ly) in [(0, 30), (16, 62)]:
    for x in range(lx, lx + 16):
        if r.random() < 0.5:
            W.putpixel((x, ly + 1), shade(ROBE, 0.6) + (255,))

W.save(os.path.join(ENTITY, "weeper.png"))
print("ok")
