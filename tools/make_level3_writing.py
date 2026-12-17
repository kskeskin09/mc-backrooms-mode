"""Red spray-painted writing on the Level 3 tunnel walls (Kerem's texts), with paint drips under the letters, like
the STAY TOGETHER writing of Level 0. Each text is cut into 16x16 tiles painted on the dirty white wall; also writes
the decal block's blockstate and models. Keep TEXTS in sync with Level3Layout.TEXTS.
Run: python3 tools/make_level3_writing.py   (after make_level3_textures.py)"""
import json, os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src/main/resources/assets/backrooms")
BLOCK = os.path.join(ASSETS, "textures/block")

TEXTS = [
    "OUTSIDE IS SAFER THAN INSIDE",
    "IT KILLED EVERYBODY",
    "RUN AWAY",
    "IT'S COMING FOR YOU",
    "I'D RATHER DIE BY THE BOMBS",
    "IT KILLED MY FAMILY",
    "IT CAN'T MOVE IN THE LIGHT",
]
# Scare (never placed by the layout): a writing turns into one of these while you look at it. 3 tiles each, right
# after the normal ones. Keep in sync with Level3Layout.HIDDEN_TEXTS.
HIDDEN = ["BEHIND YOU", "IT SEES YOU"]

FONT = {  # 3x5 pixel font
    "A": [".#.", "#.#", "###", "#.#", "#.#"],
    "B": ["##.", "#.#", "##.", "#.#", "##."],
    "C": ["###", "#..", "#..", "#..", "###"],
    "D": ["##.", "#.#", "#.#", "#.#", "##."],
    "E": ["###", "#..", "##.", "#..", "###"],
    "F": ["###", "#..", "##.", "#..", "#.."],
    "G": ["###", "#..", "#.#", "#.#", "###"],
    "H": ["#.#", "#.#", "###", "#.#", "#.#"],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "K": ["#.#", "#.#", "##.", "#.#", "#.#"],
    "L": ["#..", "#..", "#..", "#..", "###"],
    "M": ["#.#", "###", "###", "#.#", "#.#"],
    "N": ["##.", "#.#", "#.#", "#.#", "#.#"],
    "O": ["###", "#.#", "#.#", "#.#", "###"],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "S": ["###", "#..", "###", "..#", "###"],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "U": ["#.#", "#.#", "#.#", "#.#", "###"],
    "V": ["#.#", "#.#", "#.#", "#.#", ".#."],
    "W": ["#.#", "#.#", "###", "###", "#.#"],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "'": [".#.", ".#.", "...", "...", "..."],
    " ": ["...", "...", "...", "...", "..."],
}


def paint(img, x, y, r, f=1.0):
    """Spray paint pixel: dark red with uneven density."""
    c = (int((150 + r.randint(-22, 14)) * f), int((20 + r.randint(-8, 8)) * f), int(14 * f))
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c + (255,))


def tiles(text):
    return (len(text) * 4 - 1 + 4 + 15) // 16


def main():
    wall = Image.open(os.path.join(BLOCK, "bunker_wall_upper.png")).convert("RGBA")
    index = 0
    for n, text in enumerate(TEXTS + HIDDEN):
        r = random.Random(100 + n)
        count = tiles(text)
        strip = Image.new("RGBA", (16 * count, 16))
        for i in range(count):
            strip.paste(wall, (i * 16, 0))
        width = len(text) * 4 - 1
        x = (16 * count - width) // 2
        top = 3 + r.randint(0, 1)
        columns = []
        for ch in text:
            glyph = FONT[ch]
            # hand painted: letters sit a little unevenly
            dy = r.choice([0, 0, 0, 1, -1]) if ch != " " else 0
            for j, row in enumerate(glyph):
                for i, b in enumerate(row):
                    if b == "#":
                        paint(strip, x + i, top + j + dy, r)
                        if j == 4:
                            columns.append((x + i, top + j + dy))
            x += 4
        # paint runs down from the bottom of the letters
        r.shuffle(columns)
        for (cx, cy) in columns[: max(3, len(columns) // 4)]:
            length = r.choice([1, 1, 2, 2, 3, 4, 6])
            for k in range(1, length + 1):
                paint(strip, cx, cy + k, r, 1.0 - 0.06 * k)
        for i in range(count):
            strip.crop((i * 16, 0, i * 16 + 16, 16)).save(os.path.join(BLOCK, "bunker_writing_%d.png" % (index + i)))
            model = {
                "parent": "minecraft:block/orientable",
                "textures": {
                    "front": "backrooms:block/bunker_writing_%d" % (index + i),
                    "side": "backrooms:block/bunker_wall_upper",
                    "top": "backrooms:block/bunker_wall_upper",
                    "particle": "backrooms:block/bunker_wall_upper",
                },
            }
            with open(os.path.join(ASSETS, "models/block/bunker_writing_%d.json" % (index + i)), "w") as f:
                json.dump(model, f, indent=2)
                f.write("\n")
        index += count
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for t in range(index):
            v = {"model": "backrooms:block/bunker_writing_%d" % t}
            if rot:
                v["y"] = rot
            variants["facing=%s,tile=%d" % (facing, t)] = v
    with open(os.path.join(ASSETS, "blockstates/bunker_writing.json"), "w") as f:
        json.dump({"variants": variants}, f, indent=2)
        f.write("\n")
    with open(os.path.join(ASSETS, "items/bunker_writing.json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:block/bunker_writing_0"}}, f, indent=2)
        f.write("\n")
    print("tiles", index)


main()
