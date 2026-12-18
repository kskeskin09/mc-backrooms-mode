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


def tiles(text):
    return (len(text) * 4 - 1 + 4 + 15) // 16


def layout(text, seed, count, x0=None):
    """Paint pixels of a text on a strip of `count` tiles: [(letter index, letter x, x, y, rgba)], drips included
    (a drip belongs to the letter it runs down from)."""
    r = random.Random(seed)
    width = len(text) * 4 - 1
    x = (16 * count - width) // 2 if x0 is None else x0
    top = 3 + r.randint(0, 1)
    out, columns = [], []
    for li, ch in enumerate(text):
        glyph = FONT[ch]
        # hand painted: letters sit a little unevenly
        dy = r.choice([0, 0, 0, 1, -1]) if ch != " " else 0
        for j, row in enumerate(glyph):
            for i, b in enumerate(row):
                if b == "#":
                    out.append([li, x, x + i, top + j + dy, 1.0])
                    if j == 4:
                        columns.append((li, x, x + i, top + j + dy))
        x += 4
    # paint runs down from the bottom of the letters
    r.shuffle(columns)
    for (li, lx, cx, cy) in columns[: max(3, len(columns) // 4)]:
        length = r.choice([1, 1, 2, 2, 3, 4, 6])
        for k in range(1, length + 1):
            out.append([li, lx, cx, cy + k, 1.0 - 0.06 * k])
    # spray paint: dark red with uneven density
    for px in out:
        f = px[4]
        px[4] = (int((150 + r.randint(-22, 14)) * f), int((20 + r.randint(-8, 8)) * f), int(14 * f), 255)
    return out


def strip(wall, count, pixels):
    img = Image.new("RGBA", (16 * count, 16))
    for i in range(count):
        img.paste(wall, (i * 16, 0))
    for (_, _, x, y, c) in pixels:
        if 0 <= x < img.width and 0 <= y < img.height:
            img.putpixel((x, y), c)
    return img


def hidden_x0(text, count, hidden):
    """Where the hidden text starts on a writing's strip: where the writing starts, moved left in whole letters if
    it would not fit (so its letters sit exactly where the writing's letters were)."""
    w = 16 * count
    x0 = (w - (len(text) * 4 - 1)) // 2
    end = x0 + len(hidden) * 4 - 1
    if end > w - 1:
        x0 -= 4 * ((end - (w - 1) + 3) // 4)
    return x0


def main():
    wall = Image.open(os.path.join(BLOCK, "bunker_wall_upper.png")).convert("RGBA")
    wall_bytes = wall.tobytes()
    tiles_out = []          # tile images, in TILE order
    known = {}              # image bytes -> tile index
    starts = []

    def add(img):
        b = img.tobytes()
        if b == wall_bytes:
            return -1           # plain wall: the client puts the real wall block back
        if b not in known:
            known[b] = len(tiles_out)
            tiles_out.append(img)
        return known[b]

    # the writings the layout places: tiles 0.. in order (Level3Layout.tileStart)
    for n, text in enumerate(TEXTS):
        count = tiles(text)
        starts.append(len(tiles_out))
        img = strip(wall, count, layout(text, 100 + n, count))
        for i in range(count):
            tiles_out.append(img.crop((i * 16, 0, i * 16 + 16, 16)))
            known.setdefault(tiles_out[-1].tobytes(), len(tiles_out) - 1)
    total = len(tiles_out)
    # Kerem (2026-12-18): the writing turns into the hidden text letter by letter, left to right, in about 1.5 s.
    # frames[text][hidden][step] = TILE of each of the writing's tiles (-1 = plain wall)
    frames = []
    for n, text in enumerate(TEXTS):
        count = tiles(text)
        orig = layout(text, 100 + n, count)
        per_hidden = []
        for h, hid in enumerate(HIDDEN):
            x0 = hidden_x0(text, count, hid)
            new = layout(hid, 100 + len(TEXTS) + h, count, x0)
            first = min(p[1] for p in orig + new)
            last = max(p[1] for p in orig + new)
            steps = []
            k = 0
            while True:
                edge = first + 4 * k
                pixels = [p for p in orig if p[1] >= edge] + [p for p in new if p[1] < edge]
                img = strip(wall, count, pixels)
                steps.append([add(img.crop((i * 16, 0, i * 16 + 16, 16))) for i in range(count)])
                if edge > last:
                    break
                k += 1
            per_hidden.append(steps[1:])
        frames.append(per_hidden)

    for i, img in enumerate(tiles_out):
        img.save(os.path.join(BLOCK, "bunker_writing_%d.png" % i))
        model = {
            "parent": "minecraft:block/orientable",
            "textures": {
                "front": "backrooms:block/bunker_writing_%d" % i,
                "side": "backrooms:block/bunker_wall_upper",
                "top": "backrooms:block/bunker_wall_upper",
                "particle": "backrooms:block/bunker_wall_upper",
            },
        }
        with open(os.path.join(ASSETS, "models/block/bunker_writing_%d.json" % i), "w") as f:
            json.dump(model, f, indent=2)
            f.write("\n")
    # drop tiles of an older, longer run
    i = len(tiles_out)
    while os.path.exists(os.path.join(BLOCK, "bunker_writing_%d.png" % i)):
        os.remove(os.path.join(BLOCK, "bunker_writing_%d.png" % i))
        os.remove(os.path.join(ASSETS, "models/block/bunker_writing_%d.json" % i))
        i += 1
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for t in range(len(tiles_out)):
            v = {"model": "backrooms:block/bunker_writing_%d" % t}
            if rot:
                v["y"] = rot
            variants["facing=%s,tile=%d" % (facing, t)] = v
    with open(os.path.join(ASSETS, "blockstates/bunker_writing.json"), "w") as f:
        json.dump({"variants": variants}, f, indent=1)
        f.write("\n")
    with open(os.path.join(ASSETS, "items/bunker_writing.json"), "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "backrooms:block/bunker_writing_0"}}, f, indent=2)
        f.write("\n")
    # the frame table for the client (and the tile count for the block)
    rows = []
    for n in range(len(TEXTS)):
        hs = []
        for h in range(len(HIDDEN)):
            hs.append("{" + ", ".join("{" + ", ".join(str(t) for t in step) + "}" for step in frames[n][h]) + "}")
        rows.append("\t\t\t{" + ",\n\t\t\t ".join(hs) + "}")
    java = """package com.kskeskin.backrooms.world;

/** GENERATED by tools/make_level3_writing.py - do not edit. Tiles of the Level 3 writings and of the scare frames. */
public final class Level3WritingFrames {
	/** Tiles (BunkerWritingBlock.TILE values) in all: the placed writings, then the scare frames. */
	public static final int TILE_COUNT = %d;
	/** Tiles of the writings the layout places (Level3Layout.TOTAL_TILES must match). */
	public static final int PLACED_TILES = %d;
	/**
	 * Scare: writing TEXTS[text] turning into HIDDEN_TEXTS[hidden] letter by letter, left to right:
	 * FRAMES[text][hidden][step][tile of the writing] = TILE, or -1 for plain wall. The last step is the hidden text.
	 */
	public static final int[][][][] FRAMES = {
%s
	};

	private Level3WritingFrames() {
	}
}
""" % (len(tiles_out), total, ",\n".join(rows))
    with open(os.path.join(HERE, "..", "src/main/java/com/kskeskin/backrooms/world/Level3WritingFrames.java"), "w") as f:
        f.write(java)
    print("tiles", len(tiles_out), "placed", total, "steps", [[len(x) for x in f] for f in frames])


main()
