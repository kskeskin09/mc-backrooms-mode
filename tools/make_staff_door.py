"""Textures for the Level 3 -> 4 staff door (32 px): painted grey steel door, a "STAFF" plate up top and a cream
coloured lever handle. Writes staff_door_top/bottom.png (block) and staff_door.png (item)."""
import random
from PIL import Image

OUT = "src/main/resources/assets/backrooms/textures/"
random.seed(7)
S = 32
FONT = {
    "S": ["111", "100", "111", "001", "111"],
    "T": ["111", "010", "010", "010", "010"],
    "A": ["010", "101", "111", "101", "101"],
    "F": ["111", "100", "110", "100", "100"],
}
BODY = (112, 118, 116)
FRAME = (70, 74, 74)
CREAM = (236, 224, 190)
CREAM_DARK = (196, 182, 146)


def body():
    im = Image.new("RGB", (S, S))
    for y in range(S):
        for x in range(S):
            n = random.randint(-5, 5)
            im.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in BODY))
    return im


def frame(im, top):
    for y in range(S):
        for x in (0, 1, S - 2, S - 1):
            im.putpixel((x, y), FRAME)
    if top:
        for x in range(S):
            im.putpixel((x, 0), FRAME)
            im.putpixel((x, 1), FRAME)


def top():
    im = body()
    frame(im, True)
    # the plate: cream, dark border, dark letters
    x0, y0, x1, y1 = 5, 10, 26, 18
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            edge = y in (y0, y1) or x in (x0, x1)
            im.putpixel((x, y), (60, 60, 58) if edge else CREAM)
    cx = x0 + 2
    for ch in "STAFF":
        rows = FONT[ch]
        for r, row in enumerate(rows):
            for c, v in enumerate(row):
                if v == "1":
                    im.putpixel((cx + c, y0 + 2 + r), (40, 40, 40))
        cx += 4
    return im


def bottom():
    im = body()
    frame(im, False)
    # lever handle near the top of the lower half, on the opening side
    for x in range(20, 28):
        for y in (3, 4):
            im.putpixel((x, y), CREAM if y == 3 else CREAM_DARK)
    for y in range(1, 7):
        for x in (26, 27):
            im.putpixel((x, y), CREAM if x == 26 else CREAM_DARK)
    # scuffed kick plate
    for y in range(26, S):
        for x in range(2, S - 2):
            g = 150 + random.randint(-8, 8)
            im.putpixel((x, y), (g, g, g - 4))
    return im


t, b = top(), bottom()
t.save(OUT + "block/staff_door_top.png")
b.save(OUT + "block/staff_door_bottom.png")
item = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
small = Image.new("RGB", (S, 2 * S))
small.paste(t, (0, 0))
small.paste(b, (0, S))
small = small.resize((8, 16), Image.BOX)
item.paste(small, (4, 0))
item.save(OUT + "item/staff_door.png")
prev = Image.new("RGB", (S, 2 * S))
prev.paste(t, (0, 0))
prev.paste(b, (0, S))
prev.resize((S * 6, S * 12), Image.NEAREST).save("/tmp/staff.png")
print("ok")
