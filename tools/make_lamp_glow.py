"""Makes the ceiling lamps read as light sources (Kerem 2026-12-18): the lamp faces are drawn full bright and
unshaded, and ceiling lamps get a soft translucent glow on the ceiling around them.
Writes the glow textures and the lamp block/item models. Run: python3 tools/make_lamp_glow.py"""
import json, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/backrooms")
TEX = os.path.join(ROOT, "textures/block")
MODELS = os.path.join(ROOT, "models/block")
ITEMS = os.path.join(ROOT, "items")

# glow plane: 40 px wide (the lamp's 16 plus 12 on each side), 0.3 px below the lamp's bottom face
GLOW_FROM, GLOW_TO, GLOW_Y = -12, 28, -0.3


def glow(name, color, strength):
    n = 64
    img = Image.new("RGBA", (n, n))
    # the lamp covers the middle 16/40 of the plane
    lo, hi = n * 12 / 40, n * 28 / 40
    for x in range(n):
        for y in range(n):
            cx, cy = x + 0.5, y + 0.5
            dx = max(lo - cx, 0, cx - hi)
            dy = max(lo - cy, 0, cy - hi)
            d = (dx * dx + dy * dy) ** 0.5 / lo  # 0 at the lamp's edge, 1 at the plane's edge
            if dx == 0 and dy == 0:
                a = strength * 0.35  # over the lamp itself: just a little haze
            else:
                a = strength * max(0.0, 1.0 - d) ** 2.2
            img.putpixel((x, y), color + (int(round(a * 255)),))
    img.save(os.path.join(TEX, name + ".png"))


def write(path, data):
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def cube(tex):
    faces = {d: {"texture": "#all", "cullface": d} for d in ("down", "up", "north", "south", "west", "east")}
    return {"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15, "faces": faces}


def lamp(model, texture, glow_tex=None):
    elements = [cube(texture)]
    textures = {"all": texture, "particle": texture}
    if glow_tex:
        textures["glow"] = glow_tex
        elements.append({"from": [GLOW_FROM, GLOW_Y, GLOW_FROM], "to": [GLOW_TO, GLOW_Y, GLOW_TO], "shade": False,
                         "light_emission": 15, "faces": {"down": {"texture": "#glow", "uv": [0, 0, 16, 16]}}})
    write(os.path.join(MODELS, model + ".json"),
          {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": textures, "elements": elements})


glow("lamp_glow_warm", (255, 248, 222), 0.55)
glow("lamp_glow_cool", (236, 244, 255), 0.5)

# ceiling lamps: bright face + glow
lamp("fluorescent_light", "backrooms:block/fluorescent_light", "backrooms:block/lamp_glow_warm")
lamp("motion_light_on", "backrooms:block/motion_light_on", "backrooms:block/lamp_glow_cool")
lamp("bunker_light_on", "backrooms:block/bunker_light_on", "backrooms:block/lamp_glow_cool")
# full bright faces only (whole white-room ceilings, the bunker fitting's side tubes, pool lamps, items)
for m, t in [("white_room_light", "white_room_light"), ("bunker_light_side_on", "bunker_light_on"),
             ("pool_lamp", "pool_lamp"), ("pool_red_lamp", "pool_red_lamp"),
             ("fluorescent_light_item", "fluorescent_light"), ("motion_light_on_item", "motion_light_on"),
             ("bunker_light_on_item", "bunker_light_on")]:
    lamp(m, "backrooms:block/" + t)

for item, model in [("fluorescent_light", "fluorescent_light_item"), ("flickering_light", "fluorescent_light_item"),
                    ("nervous_flickering_light", "fluorescent_light_item"), ("motion_light", "motion_light_on_item"),
                    ("bunker_light", "bunker_light_on_item"), ("bunker_light_side", "bunker_light_side_on")]:
    write(os.path.join(ITEMS, item + ".json"), {"model": {"type": "minecraft:model", "model": "backrooms:block/" + model}})
