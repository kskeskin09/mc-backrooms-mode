"""Textures, block models and blockstates for the scares (Kerem's plan, 2026-12-17).
  entity/watchman.png (+_glow)      - Level 1's Watchman: all black, fedora, old lantern (128x64)
  entity/runner.png (+_eyes)        - Level 5's runner: thin, ash grey, white eyes (64x64)
  entity/apparition.png (+_eyes)    - scare figures: a pitch black shape with faint eyes (64x64)
  entity/apparition_face.png        - the pale face in a window / the ghost train (64x64)
  entity/train.png (+_glow)         - Level 4's train car (128x64, one pixel = half a block)
  entity/hand.png                   - Level 7's hand (64x64)
  gui/jumpscare.png                 - the jumpscare face (256x256)
  gui/watchman_face.png             - caught by the Watchman (jumpscare)
  gui/dark_face.png                 - Level 0 dark corridor face (Kerem's creature, transparent sides)
  block/metro_lamp_glass_glare/_dead, metro_lamp_glare/_dead models + blockstates (Level 5)
  block/pool_lamp_off               - a pool lamp gone out (Level 6)
  block/mirror_0..2                 - washroom mirror: empty / white-coated figure / the same in bloody clothes
Run: python3 tools/make_scare_textures.py   (needs Pillow and numpy)
"""
import json, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

here = os.path.dirname(os.path.abspath(__file__))
res = os.path.join(here, "..", "src/main/resources/assets/backrooms")
rng = np.random.default_rng(1217)


def path(*p):
    f = os.path.join(res, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def noisy(color, w, h, amount=12):
    a = np.zeros((h, w, 4), dtype=np.int16)
    a[..., :3] = color
    a[..., :3] += rng.integers(-amount, amount + 1, (h, w, 1))
    a[..., 3] = 255
    return np.clip(a, 0, 255).astype(np.uint8)


def box(img, u, v, w, h, d, faces):
    """Paint a model box's UV area (Minecraft box UV): faces = dict(top, bottom, right, front, left, back) -> RGB or fn(w,h)->array."""
    regions = {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h),
    }
    for name, (x, y, ww, hh) in regions.items():
        f = faces.get(name, faces.get("all"))
        if f is None or ww <= 0 or hh <= 0:
            continue
        arr = f(ww, hh) if callable(f) else noisy(f, ww, hh, 8)
        img.paste(Image.fromarray(arr, "RGBA"), (x, y))


def humanoid(img, skin, cloth, legs, face=None, eyes=None):
    """The standard 64x64 humanoid layout (head 0,0; body 16,16; right arm 40,16; right leg 0,16; left arm 32,48; left leg 16,48)."""
    box(img, 0, 0, 8, 8, 8, {"all": skin, "front": face or skin})
    box(img, 16, 16, 8, 12, 4, {"all": cloth})
    box(img, 40, 16, 4, 12, 4, {"all": cloth})
    box(img, 32, 48, 4, 12, 4, {"all": cloth})
    box(img, 0, 16, 4, 12, 4, {"all": legs})
    box(img, 16, 48, 4, 12, 4, {"all": legs})


def save(img, *p):
    img.save(path(*p))
    print(os.path.join(*p), img.size)


def eyes_face(base, eye, glow=False):
    def f(w, h):
        a = noisy(base, w, h, 6)
        if glow:
            a[...] = 0
        a[4, 1:3, :3] = eye
        a[4, 5:7, :3] = eye
        a[4, 1:3, 3] = 255
        a[4, 5:7, 3] = 255
        return a
    return f


def watchman():
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    black, coat = (14, 14, 16), (20, 20, 24)
    # the face is in the hat's shadow: only a hint of pale chin
    def face(w, h):
        a = noisy((10, 10, 12), w, h, 4)
        a[6:8, 2:6, :3] = (58, 52, 48)
        return a
    humanoid(img, black, coat, (16, 16, 18), face=face)
    box(img, 64, 0, 13, 1, 13, {"all": (24, 22, 22)})
    box(img, 64, 16, 9, 4, 9, {"all": (26, 24, 24), "front": (30, 28, 28)})
    # hat band
    d = ImageDraw.Draw(img)
    d.rectangle((64, 16 + 9 + 3, 64 + 36 - 1, 16 + 9 + 3), fill=(60, 20, 18, 255))
    box(img, 64, 32, 2, 2, 2, {"all": (40, 36, 30)})
    lantern = lambda w, h: lantern_face(w, h)
    box(img, 64, 40, 5, 7, 5, {"all": lantern, "top": (36, 32, 26), "bottom": (36, 32, 26)})
    save(img, "textures", "entity", "watchman.png")
    glow = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    gl = lambda w, h: lantern_face(w, h, glow=True)
    box(glow, 64, 40, 5, 7, 5, {"all": gl})
    save(glow, "textures", "entity", "watchman_glow.png")


def lantern_face(w, h, glow=False):
    a = np.zeros((h, w, 4), dtype=np.uint8)
    if not glow:
        a[...] = (36, 32, 26, 255)
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if glow:
                a[y, x] = (255, 190, 90, 255) if 2 <= y <= h - 3 else (140, 90, 40, 255)
            else:
                a[y, x] = (230, 170, 80, 255)
    return a


def runner():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    grey = (78, 76, 74)
    humanoid(img, grey, (70, 68, 66), (66, 64, 62), face=eyes_face(grey, (235, 235, 225)))
    # ribs / dirt
    d = ImageDraw.Draw(img)
    for y in range(22, 28, 2):
        d.line((20, y, 27, y), fill=(52, 50, 48, 255))
    save(img, "textures", "entity", "runner.png")
    eyes = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    box(eyes, 0, 0, 8, 8, 8, {"front": eyes_face((0, 0, 0), (200, 200, 190), glow=True)})
    save(eyes, "textures", "entity", "runner_eyes.png")


def apparition():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    black = (6, 6, 7)
    humanoid(img, black, black, black, face=eyes_face(black, (40, 40, 40)))
    save(img, "textures", "entity", "apparition.png")
    eyes = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    box(eyes, 0, 0, 8, 8, 8, {"front": eyes_face((0, 0, 0), (120, 118, 112), glow=True)})
    save(eyes, "textures", "entity", "apparition_eyes.png")
    face = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    pale = (196, 192, 184)

    def pale_face(w, h):
        a = noisy(pale, w, h, 10)
        a[2:5, 1:3, :3] = (8, 8, 8)
        a[2:5, 5:7, :3] = (8, 8, 8)
        a[6, 2:6, :3] = (40, 20, 20)
        a[7, 3:5, :3] = (30, 14, 14)
        return a
    box(face, 0, 0, 8, 8, 8, {"all": (170, 166, 160), "front": pale_face, "top": (20, 20, 20)})
    save(face, "textures", "entity", "apparition_face.png")


def train():
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    w, h, d = 7, 8, 29
    body = (150, 152, 150)

    def side(ww, hh, g=False):
        a = np.zeros((hh, ww, 4), dtype=np.uint8) if g else noisy(body, ww, hh, 8)
        if not g:
            a[hh - 2:, :, :3] = (40, 40, 42)          # skirt / bogies
            a[hh - 3, :, :3] = (170, 40, 36)         # red stripe
        for x in range(1, ww - 1):
            if x % 5 in (1, 2, 3):
                a[2:4, x, :3] = (255, 236, 180) if g else (210, 200, 160)
                a[2:4, x, 3] = 255
        if not g:
            for x in range(0, ww, 10):
                a[1:hh - 2, x, :3] = (90, 90, 92)    # door seams
        return a

    def front(ww, hh, g=False):
        a = np.zeros((hh, ww, 4), dtype=np.uint8) if g else noisy(body, ww, hh, 8)
        if not g:
            a[1:4, 1:ww - 1, :3] = (30, 34, 40)      # cab window
            a[hh - 2:, :, :3] = (40, 40, 42)
        a[5, 1, :] = (255, 250, 220, 255)
        a[5, ww - 2, :] = (255, 250, 220, 255)
        return a
    box(img, 0, 0, w, h, d, {"all": body, "right": side, "left": side, "front": front, "back": front,
                             "top": (110, 112, 112), "bottom": (30, 30, 30)})
    box(glow, 0, 0, w, h, d, {"right": lambda a, b: side(a, b, True), "left": lambda a, b: side(a, b, True),
                              "front": lambda a, b: front(a, b, True)})
    save(img, "textures", "entity", "train.png")
    save(glow, "textures", "entity", "train_glow.png")


def hand():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    skin = (150, 140, 132)

    def bloody(w, h):
        a = noisy(skin, w, h, 14)
        for _ in range(max(1, w * h // 12)):
            x, y = rng.integers(0, w), rng.integers(0, h)
            a[y, x, :3] = (110 + rng.integers(0, 40), 10, 12)
        # lower part soaked
        a[int(h * 0.6):, :, :3] = (a[int(h * 0.6):, :, :3] * np.array([0.8, 0.12, 0.12])).astype(np.uint8)
        return a
    box(img, 0, 0, 6, 30, 6, {"all": bloody})
    box(img, 24, 0, 8, 8, 4, {"all": bloody})
    box(img, 0, 36, 2, 9, 2, {"all": skin})
    box(img, 8, 36, 2, 6, 2, {"all": skin})
    save(img, "textures", "entity", "hand.png")


def jumpscare():
    s = 256
    img = Image.new("RGB", (s, s), (0, 0, 0))
    d = ImageDraw.Draw(img)
    # a pale, too-long face filling the screen
    d.ellipse((38, 6, 218, 270), fill=(206, 200, 190))
    # hollow eyes
    for cx in (92, 164):
        d.ellipse((cx - 30, 92, cx + 30, 150), fill=(4, 4, 4))
        d.ellipse((cx - 4, 116, cx + 4, 124), fill=(220, 220, 210))
    # gaping mouth
    d.ellipse((88, 178, 168, 262), fill=(10, 2, 2))
    for x in range(94, 164, 9):
        d.polygon([(x, 182), (x + 6, 182), (x + 3, 196)], fill=(190, 180, 150))
    # dark streaks
    for _ in range(40):
        x = int(rng.integers(40, 216))
        y = int(rng.integers(20, 240))
        d.line((x, y, x + int(rng.integers(-3, 4)), y + int(rng.integers(10, 40))), fill=(90, 20, 18), width=2)
    img = img.filter(ImageFilter.GaussianBlur(1.2))
    a = np.asarray(img).astype(np.int16)
    a += rng.integers(-28, 29, (s, s, 1))
    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB")
    save(img, "textures", "gui", "jumpscare.png")


def dark_face():
    """Level 0's dark corridor face (Kerem): round, black mask, glowing eyes, long pointed fox/rabbit ears,
    gold teeth with broken ones. Transparent around it, so the sides of the screen stay open."""
    s = 256
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    fur, inner = (34, 30, 30, 255), (70, 36, 40, 255)
    # long pointed ears, leaning out a little
    d.polygon([(70, 120), (40, 2), (112, 96)], fill=fur)
    d.polygon([(186, 120), (216, 2), (144, 96)], fill=fur)
    d.polygon([(76, 110), (50, 20), (102, 96)], fill=inner)
    d.polygon([(180, 110), (206, 20), (154, 96)], fill=inner)
    # round head, the black mask over all of it
    d.ellipse((40, 72, 216, 248), fill=fur)
    d.ellipse((52, 84, 204, 236), fill=(8, 8, 10, 255))
    # glowing eyes (with a glow around them)
    glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for cx in (98, 158):
        gd.ellipse((cx - 22, 128, cx + 22, 160), fill=(255, 220, 120, 200))
    glow = glow.filter(ImageFilter.GaussianBlur(9))
    img = Image.alpha_composite(img, glow)
    d = ImageDraw.Draw(img)
    for cx in (98, 158):
        d.ellipse((cx - 14, 136, cx + 14, 154), fill=(255, 246, 200, 255))
        d.ellipse((cx - 4, 139, cx + 4, 151), fill=(255, 255, 255, 255))
    # wide grin with gold teeth, some broken off
    d.chord((72, 160, 184, 226), 0, 180, fill=(20, 4, 4, 255))
    x = 78
    i = 0
    while x < 178:
        w = 9
        broken = i in (2, 5, 9)
        top = 192 if not broken else 192
        h = 16 if not broken else 7
        gold = (212, 168, 52, 255) if i % 2 == 0 else (190, 146, 40, 255)
        if broken:
            d.polygon([(x, top), (x + w, top), (x + w - 2, top + h), (x + 3, top + h - 3)], fill=gold)
        else:
            d.polygon([(x, top), (x + w, top), (x + w // 2, top + h)], fill=gold)
        x += w + 1
        i += 1
    for k, x in enumerate(range(86, 172, 12)):
        if k == 3:
            continue
        d.polygon([(x, 222), (x + 9, 222), (x + 4, 208)], fill=(200, 158, 46, 255))
    a = np.asarray(img).astype(np.int16)
    mask = a[..., 3] > 0
    a[..., :3] += (rng.integers(-10, 11, (s, s, 1)) * mask[..., None])
    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
    save(img, "textures", "gui", "dark_face.png")


def watchman_face():
    """Caught by the Watchman: a face in the dark under the fedora's brim, lit from below by the lantern."""
    s = 256
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # hat
    d.rectangle((70, 0, 186, 60), fill=(18, 16, 16, 255))
    d.ellipse((10, 46, 246, 92), fill=(22, 20, 20, 255))
    d.rectangle((70, 44, 186, 54), fill=(60, 20, 18, 255))
    # face: long, grey, lit from below
    face = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    fd = ImageDraw.Draw(face)
    fd.ellipse((62, 66, 194, 256), fill=(120, 108, 96, 255))
    grad = np.zeros((s, s, 4), dtype=np.float32)
    yy = np.arange(s)[:, None]
    light = np.clip((yy - 80) / 170.0, 0, 1)
    a = np.asarray(face).astype(np.float32)
    a[..., 0] *= 0.35 + 0.95 * light
    a[..., 1] *= 0.3 + 0.75 * light
    a[..., 2] *= 0.25 + 0.45 * light
    face = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
    img = Image.alpha_composite(face, img)
    d = ImageDraw.Draw(img)
    # deep dark eye holes with tiny lantern glints, a wide stretched mouth
    for cx in (100, 156):
        d.ellipse((cx - 20, 102, cx + 20, 140), fill=(4, 3, 3, 255))
        d.ellipse((cx - 3, 118, cx + 3, 124), fill=(255, 200, 110, 255))
    d.ellipse((92, 186, 164, 246), fill=(10, 3, 3, 255))
    for x in range(98, 160, 8):
        d.polygon([(x, 190), (x + 6, 190), (x + 3, 202)], fill=(170, 160, 130, 255))
    img = img.filter(ImageFilter.GaussianBlur(0.8))
    a = np.asarray(img).astype(np.int16)
    mask = a[..., 3] > 0
    a[..., :3] += rng.integers(-14, 15, (s, s, 1)) * mask[..., None]
    save(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA"), "textures", "gui", "watchman_face.png")


def write_json(obj, *p):
    with open(path(*p), "w") as f:
        json.dump(obj, f, indent=2)


def metro_lamp_variants():
    glass = Image.open(path("textures", "block", "metro_lamp_glass.png")).convert("RGBA")
    a = np.asarray(glass).astype(np.float32)
    glare = a.copy()
    glare[..., :3] = 255 - (255 - glare[..., :3]) * 0.15
    dead = a.copy()
    dead[..., :3] = dead[..., :3] * 0.18 + 10
    Image.fromarray(np.clip(glare, 0, 255).astype(np.uint8), "RGBA").save(path("textures", "block", "metro_lamp_glass_glare.png"))
    Image.fromarray(np.clip(dead, 0, 255).astype(np.uint8), "RGBA").save(path("textures", "block", "metro_lamp_glass_dead.png"))
    base = json.load(open(path("models", "block", "metro_lamp.json")))
    bs = json.load(open(path("blockstates", "metro_lamp.json")))
    for v in ("glare", "dead"):
        m = json.loads(json.dumps(base))
        m["textures"]["glass"] = "backrooms:block/metro_lamp_glass_" + v
        write_json(m, "models", "block", "metro_lamp_" + v + ".json")
        b = json.loads(json.dumps(bs).replace("backrooms:block/metro_lamp\"", "backrooms:block/metro_lamp_" + v + "\""))
        write_json(b, "blockstates", "metro_lamp_" + v + ".json")
        write_json({"model": {"type": "minecraft:model", "model": "backrooms:block/metro_lamp_" + v}}, "items", "metro_lamp_" + v + ".json")
    print("metro_lamp_glare / _dead")


def pool_lamp_off():
    lamp = np.asarray(Image.open(path("textures", "block", "pool_lamp.png")).convert("RGB")).astype(np.float32)
    off = lamp * 0.55 + np.array([10, 12, 14])
    Image.fromarray(np.clip(off, 0, 255).astype(np.uint8), "RGB").save(path("textures", "block", "pool_lamp_off.png"))
    write_json({"parent": "minecraft:block/cube_all", "textures": {"all": "backrooms:block/pool_lamp_off"}}, "models", "block", "pool_lamp_off.json")
    write_json({"variants": {"": {"model": "backrooms:block/pool_lamp_off"}}}, "blockstates", "pool_lamp_off.json")
    write_json({"model": {"type": "minecraft:model", "model": "backrooms:block/pool_lamp_off"}}, "items", "pool_lamp_off.json")
    print("pool_lamp_off")


def mirrors():
    s = 32
    for fig in range(3):
        a = np.zeros((s, s, 3), dtype=np.float32)
        # the room behind you in the glass: pale tiles, a lamp glow at the top, a soft gradient
        yy, xx = np.mgrid[0:s, 0:s]
        a[...] = np.array([168, 182, 186]) - yy[..., None] * 0.9
        a[(yy % 8 == 0) | (xx % 8 == 0)] -= 18
        a[0:3, 10:22] = (235, 240, 240)
        if fig:
            # head and shoulders of somebody standing right behind you
            coat = np.array([228, 228, 222]) if fig == 1 else np.array([200, 190, 186])
            img = Image.new("RGB", (s, s))
            img.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)))
            d = ImageDraw.Draw(img)
            d.rectangle((7, 20, 25, 31), fill=tuple(int(c) for c in coat))
            d.polygon([(13, 20), (19, 20), (16, 26)], fill=(40, 40, 44))
            d.ellipse((11, 6, 21, 20), fill=(150, 140, 132))
            d.rectangle((12, 11, 14, 13), fill=(5, 5, 5))
            d.rectangle((18, 11, 20, 13), fill=(5, 5, 5))
            d.line((14, 17, 18, 17), fill=(60, 30, 30))
            if fig == 2:
                for _ in range(26):
                    x, y = int(rng.integers(7, 26)), int(rng.integers(19, 32))
                    d.point((x, y), fill=(120 + int(rng.integers(0, 50)), 8, 10))
                d.line((12, 20, 11, 30), fill=(130, 10, 12), width=2)
                d.line((22, 21, 23, 31), fill=(110, 8, 10), width=2)
                d.line((15, 19, 15, 21), fill=(130, 10, 12))
            a = np.asarray(img).astype(np.float32)
        # a glassy sheen and a thin frame
        a += (np.clip(1 - np.abs(xx - yy - 6) / 4, 0, 1) * 18)[..., None]
        a[0, :] = a[-1, :] = np.array([200, 200, 198])
        a[:, 0] = a[:, -1] = np.array([200, 200, 198])
        a += rng.normal(0, 2.5, a.shape)
        Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").save(path("textures", "block", "mirror_%d.png" % fig))
        write_json({"parent": "minecraft:block/cube", "textures": {
            "north": "backrooms:block/mirror_%d" % fig, "south": "backrooms:block/pool_tile", "east": "backrooms:block/pool_tile",
            "west": "backrooms:block/pool_tile", "up": "backrooms:block/pool_tile", "down": "backrooms:block/pool_tile",
            "particle": "backrooms:block/pool_tile"}}, "models", "block", "mirror_%d.json" % fig)
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for fig in range(3):
            v = {"model": "backrooms:block/mirror_%d" % fig}
            if y:
                v["y"] = y
            variants["facing=%s,figure=%d" % (facing, fig)] = v
    write_json({"variants": variants}, "blockstates", "mirror.json")
    write_json({"model": {"type": "minecraft:model", "model": "backrooms:block/mirror_0"}}, "items", "mirror.json")
    print("mirror_0..2")


if __name__ == "__main__":
    watchman()
    runner()
    apparition()
    train()
    hand()
    jumpscare()
    dark_face()
    watchman_face()
    metro_lamp_variants()
    pool_lamp_off()
    mirrors()
