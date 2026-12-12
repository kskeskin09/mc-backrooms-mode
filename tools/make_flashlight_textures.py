"""Textures for the flashlight (3D item model parts) and the battery item. Run: python3 tools/make_flashlight_textures.py"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/backrooms/textures/item')


def save(name, img):
    img.save(os.path.join(OUT, name + '.png'))


def solid(c, noise=()):
    img = Image.new('RGBA', (16, 16), c)
    for (x, y, cc) in noise:
        img.putpixel((x, y), cc)
    return img


# rubber body: dark grey with grip rings
body = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        ring = y % 3 == 0
        v = 38 if ring else 52 + (x * 7 + y * 3) % 6
        body.putpixel((x, y), (v, v, v + 3, 255))
save('flashlight_body', body)

# aluminium head: light grey with a highlight
head = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        v = 150 + int(40 * (1 - abs(x - 5) / 10)) - (y % 4 == 0) * 12
        head.putpixel((x, y), (v, v, v + 6, 255))
save('flashlight_head', head)

# lens: warm white glass with a reflection
lens = Image.new('RGBA', (16, 16), (236, 232, 200, 255))
for y in range(16):
    for x in range(16):
        if (x - 5) ** 2 + (y - 5) ** 2 < 8:
            lens.putpixel((x, y), (255, 255, 245, 255))
        elif x in (0, 15) or y in (0, 15):
            lens.putpixel((x, y), (190, 190, 170, 255))
save('flashlight_lens', lens)

save('flashlight_button', solid((196, 60, 40, 255)))

# battery item (flat icon): a round cell standing up, copper top
bat = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for y in range(2, 15):
    for x in range(5, 11):
        if y == 2:
            c = (150, 150, 150, 255) if 7 <= x <= 8 else (0, 0, 0, 0)
        elif y <= 5:
            c = (205, 135, 60, 255) if x not in (5, 10) else (160, 100, 45, 255)
        elif y == 14:
            c = (120, 120, 120, 255)
        else:
            c = (40, 40, 44, 255) if x not in (5, 10) else (25, 25, 28, 255)
        if c[3]:
            bat.putpixel((x, y), c)
for (x, y) in ((7, 8), (8, 8), (7, 9), (8, 9), (7, 10), (8, 10), (7, 11), (8, 11)):
    bat.putpixel((x, y), (205, 135, 60, 255))
for x in (6, 7, 8, 9):
    bat.putpixel((x, 4), (240, 190, 110, 255))
save('battery', bat)
print('ok')
