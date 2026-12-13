"""Level 5 textures -> src/main/resources/assets/backrooms/textures/block/
  metro_lamp_glass.png - ribbed glass of the bulkhead wall lamp, glowing a dim warm red
  metro_lamp_black.png - its black plastic base and cage
Run: python3 tools/make_level5_textures.py  (needs Pillow)
"""
import os, random
from PIL import Image

here = os.path.dirname(os.path.abspath(__file__))
out = os.path.join(here, "..", "src/main/resources/assets/backrooms/textures/block")
rnd = random.Random(5)

glass = Image.new("RGBA", (16, 16))
for x in range(16):
    rib = 1.0 if x % 2 == 0 else 0.78          # vertical ribs
    for y in range(16):
        core = 1.0 - abs(y - 7.5) / 12.0         # brightest along the middle (the bulb behind)
        k = rib * (0.75 + 0.25 * core) * rnd.uniform(0.95, 1.0)
        glass.putpixel((x, y), (int(255 * k), int(120 * k * k), int(80 * k * k), 255))
glass.save(os.path.join(out, "metro_lamp_glass.png"))

black = Image.new("RGBA", (16, 16))
for x in range(16):
    for y in range(16):
        v = rnd.randint(16, 30)
        black.putpixel((x, y), (v, v, v + 2, 255))
black.save(os.path.join(out, "metro_lamp_black.png"))
