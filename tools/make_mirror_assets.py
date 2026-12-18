"""Real washroom mirrors (Kerem, 2026-12-18): the mirror is a sheet of glass in the back wall; behind it the world
generator builds the changing room mirrored, and the client draws the players (and the scare figure) in it.
  block/mirror_glass_<lower|upper>_<0|1|2>  - the glass: faint cool tint and streaks, a thin aluminium frame
                                             (top on the upper row, bottom on the lower, 1/2 = viewer's left/right end)
  models/blockstates for mirror (a single face on the room side), pool_tile_skin (just the tile face of a wall)
  and pool_sink (backed=true: a mirrored sink with the wall face on its back)
  entity/apparition_coat.png, apparition_coat_bloody.png - the figure in the mirror: white coat / soaked in blood
Run: python3 tools/make_mirror_assets.py   (needs Pillow and numpy)
"""
import json, os
import numpy as np
from PIL import Image

here = os.path.dirname(os.path.abspath(__file__))
res = os.path.join(here, "..", "src/main/resources/assets/backrooms")
rng = np.random.default_rng(1812)


def path(*p):
    f = os.path.join(res, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def write(obj, *p):
    with open(path(*p), "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


FACINGS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def glass():
    s = 16
    yy, xx = np.mgrid[0:s, 0:s]
    for half in ("lower", "upper"):
        for edge in range(3):
            a = np.zeros((s, s, 4), dtype=np.float32)
            a[..., :3] = (196, 208, 214)
            a[..., 3] = 46
            # soft diagonal sheen streaks across the whole sheet (continue from block to block)
            off = 16 if half == "upper" else 0
            band = np.clip(1 - np.abs(((xx + yy + off) % 23) - 6) / 2.5, 0, 1)
            a[..., :3] += band[..., None] * 30
            a[..., 3] += band * 34
            a[..., 3] += rng.normal(0, 3, (s, s))
            frame = (176, 180, 182, 255)
            if half == "upper":
                a[0, :] = frame
            else:
                a[-1, :] = frame
            if edge == 1:
                a[:, 0] = frame
            if edge == 2:
                a[:, -1] = frame
            Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA").save(
                path("textures", "block", "mirror_glass_%s_%d.png" % (half, edge)))
            write({"textures": {"glass": "backrooms:block/mirror_glass_%s_%d" % (half, edge),
                                "particle": "backrooms:block/pool_tile"},
                   "elements": [{"from": [0, 0, 0], "to": [16, 16, 0],
                                 "faces": {"north": {"texture": "#glass", "uv": [0, 0, 16, 16]}}}]},
                  "models", "block", "mirror_%s_%d.json" % (half, edge))
    variants = {}
    for facing, y in FACINGS:
        for half in ("lower", "upper"):
            for edge in range(3):
                v = {"model": "backrooms:block/mirror_%s_%d" % (half, edge)}
                if y:
                    v["y"] = y
                variants["edge=%d,facing=%s,half=%s" % (edge, facing, "bottom" if half == "lower" else "top")] = v
    write({"variants": variants}, "blockstates", "mirror.json")
    write({"model": {"type": "minecraft:model", "model": "backrooms:block/mirror_lower_0"}}, "items", "mirror.json")
    for old in ("mirror_0", "mirror_1", "mirror_2"):
        for f in (path("textures", "block", old + ".png"), path("models", "block", old + ".json")):
            if os.path.exists(f):
                os.remove(f)


SKIN = {"from": [0, 0, 0], "to": [16, 16, 0], "faces": {"north": {"texture": "#tile", "uv": [0, 0, 16, 16]}}}


def skin():
    write({"textures": {"tile": "backrooms:block/pool_tile", "particle": "backrooms:block/pool_tile"}, "elements": [SKIN]},
          "models", "block", "pool_tile_skin.json")
    write({"variants": {"facing=%s" % f: ({"model": "backrooms:block/pool_tile_skin", "y": y} if y else
                                           {"model": "backrooms:block/pool_tile_skin"}) for f, y in FACINGS}},
          "blockstates", "pool_tile_skin.json")
    write({"model": {"type": "minecraft:model", "model": "backrooms:block/pool_tile_skin"}}, "items", "pool_tile_skin.json")


def sink_back():
    with open(path("models", "block", "pool_sink.json")) as f:
        sink = json.load(f)
    # the faucet side of the sink model (facing=south) is north: the wall face goes there, facing out
    back = {"textures": dict(sink["textures"], tile="backrooms:block/pool_tile"), "elements": sink["elements"] + [SKIN]}
    write(back, "models", "block", "pool_sink_back.json")
    variants = {}
    for i, f in enumerate(("south", "west", "north", "east")):
        for backed in ("false", "true"):
            v = {"model": "backrooms:block/pool_sink" + ("_back" if backed == "true" else "")}
            if i:
                v["y"] = i * 90
            variants["backed=%s,facing=%s" % (backed, f)] = v
    write({"variants": variants}, "blockstates", "pool_sink.json")


def noisy(color, w, h, amount=8):
    a = np.zeros((h, w, 4), dtype=np.int16)
    a[..., :3] = color
    a[..., :3] += rng.integers(-amount, amount + 1, (h, w, 1))
    a[..., 3] = 255
    return np.clip(a, 0, 255).astype(np.uint8)


def box(img, u, v, w, h, d, faces):
    regions = {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h),
    }
    for name, (x, y, ww, hh) in regions.items():
        f = faces.get(name, faces.get("all"))
        if f is None:
            continue
        arr = f(ww, hh) if callable(f) else noisy(f, ww, hh)
        img.paste(Image.fromarray(arr, "RGBA"), (x, y))


def coat_figure(bloody):
    """The figure behind you in the mirror: grey skin, dark hollow eyes, a long white coat (a doctor's or a
    lifeguard's), dark trousers. Bloody: the coat soaked from the chest down."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    skin = (150, 140, 132)
    coat = (226, 226, 220)
    legs = (40, 40, 44)

    def face(w, h):
        a = noisy(skin, w, h, 6)
        a[3:5, 1:3, :3] = (8, 8, 8)
        a[3:5, 5:7, :3] = (8, 8, 8)
        a[6, 2:6, :3] = (70, 40, 40)
        return a

    def hair(w, h):
        return noisy((34, 30, 28), w, h, 5)

    def stain(fn, amount):
        def f(w, h):
            a = fn(w, h) if callable(fn) else noisy(fn, w, h)
            if bloody:
                for _ in range(int(w * h * amount)):
                    x, y = int(rng.integers(0, w)), int(rng.integers(h // 4, h))
                    a[y, x, :3] = (110 + int(rng.integers(0, 60)), 6, 8)
                # runs straight down
                for _ in range(max(1, w // 3)):
                    x = int(rng.integers(0, w))
                    a[int(rng.integers(0, h // 2)):, x, :3] = (125, 8, 10)
            return a
        return f

    def coat_front(w, h):
        a = noisy(coat, w, h)
        a[:, w // 2 - 1:w // 2 + 1, :3] = (200, 200, 194)   # the opening of the coat
        a[0:3, w // 2 - 1:w // 2 + 1, :3] = (40, 40, 44)    # dark shirt at the neck
        return a

    box(img, 0, 0, 8, 8, 8, {"all": skin, "front": face, "top": hair, "back": hair})
    box(img, 16, 16, 8, 12, 4, {"all": stain(coat, 0.35), "front": stain(coat_front, 0.4)})
    box(img, 40, 16, 4, 12, 4, {"all": stain(coat, 0.25), "bottom": skin})
    box(img, 32, 48, 4, 12, 4, {"all": stain(coat, 0.25), "bottom": skin})
    box(img, 0, 16, 4, 12, 4, {"all": stain(legs, 0.1)})
    box(img, 16, 48, 4, 12, 4, {"all": stain(legs, 0.1)})
    img.save(path("textures", "entity", "apparition_coat_bloody.png" if bloody else "apparition_coat.png"))


if __name__ == "__main__":
    glass()
    skin()
    sink_back()
    coat_figure(False)
    coat_figure(True)
    print("mirror assets done")
