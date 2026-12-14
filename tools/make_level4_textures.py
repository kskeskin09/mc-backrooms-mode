"""Textures for Level 4 (the empty train station): hanging track signs (both faces of both halves), the platform clock
(stopped), the roller shutter and the ticket gate; the code clocks (144 faces, every 5 minutes 00:00..11:55, Kerem)
and the exit door keypad (dark / green / red). Also writes the code clock's blockstate and models.
Run from the repository root."""
import json
import os
import math
import random
from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/backrooms/textures/block/"
random.seed(4)

FONT = {
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "2": ["01110", "10001", "00001", "00010", "00100", "01000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    " ": ["000", "000", "000", "000", "000", "000", "000"],
    "<": ["0001000", "0010000", "0100000", "1111111", "0100000", "0010000", "0001000"],
    ">": ["0001000", "0000100", "0000010", "1111111", "0000010", "0000100", "0001000"],
}
BLUE = (22, 52, 110)
WHITE = (236, 238, 240)
EDGE = (40, 44, 50)


def text_width(s, scale):
    return sum((len(FONT[c][0]) + 1) * scale for c in s) - scale


def draw_text(im, s, x, y, scale, colour):
    for c in s:
        g = FONT[c]
        for gy, row in enumerate(g):
            for gx, bit in enumerate(row):
                if bit == "1":
                    for dy in range(scale):
                        for dx in range(scale):
                            im.putpixel((x + gx * scale + dx, y + gy * scale + dy), colour)
        x += (len(g[0]) + 1) * scale


def sign_half(text, align):
    """One block of a 2-block sign: 128x64 (16x8 block pixels), white text on blue, a white frame on the outer sides."""
    W, H = 128, 64
    im = Image.new("RGB", (W, H), BLUE)
    for x in range(W):
        for y in range(H):
            n = random.randint(-3, 3)
            im.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in BLUE))
    d = ImageDraw.Draw(im)
    # frame: top and bottom always, the outer end on one side only (the two halves meet in the middle)
    d.rectangle([0, 0, W - 1, 3], fill=WHITE)
    d.rectangle([0, H - 4, W - 1, H - 1], fill=WHITE)
    if align == "right":   # this half is the left block: frame on its left end
        d.rectangle([0, 0, 3, H - 1], fill=WHITE)
    else:
        d.rectangle([W - 4, 0, W - 1, H - 1], fill=WHITE)
    scale = 2
    tw = text_width(text, scale)
    x = W - 16 - tw if align == "right" else 16
    draw_text(im, text, x, (H - 7 * scale) // 2, scale, WHITE)
    # square texture (the sign uses the top half: uv 0..16 x 0..8)
    sq = Image.new("RGB", (W, W), BLUE)
    sq.paste(im, (0, 0))
    return sq


def signs():
    # as seen from the south (looking north): left block "<- HAT 2" (track 2 on the left), right block "HAT 3 ->"
    sign_half("< HAT 2", "right").save(OUT + "station_sign_south_left.png")
    sign_half("HAT 3 >", "left").save(OUT + "station_sign_south_right.png")
    # as seen from the north (looking south) the right block is on the viewer's left: "<- HAT 3", the left block "HAT 2 ->"
    sign_half("< HAT 3", "right").save(OUT + "station_sign_north_right.png")
    sign_half("HAT 2 >", "left").save(OUT + "station_sign_north_left.png")
    im = Image.new("RGB", (16, 16), EDGE)
    im.save(OUT + "station_sign_edge.png")


def clock_face(hours, minutes):
    S = 64
    im = Image.new("RGB", (S, S), (38, 46, 40))
    d = ImageDraw.Draw(im)
    c = S / 2
    d.ellipse([2, 2, S - 3, S - 3], fill=(20, 22, 24))
    d.ellipse([6, 6, S - 7, S - 7], fill=(240, 240, 236))
    for i in range(12):
        a = math.radians(i * 30)
        x0, y0 = c + 19 * math.sin(a), c - 19 * math.cos(a)
        x1, y1 = c + 25 * math.sin(a), c - 25 * math.cos(a)
        d.line([x0, y0, x1, y1], fill=(20, 20, 20), width=3)
    h = math.radians((hours % 12 + minutes / 60) * 30)
    m = math.radians(minutes * 6)
    d.line([c, c, c + 13 * math.sin(h), c - 13 * math.cos(h)], fill=(15, 15, 15), width=3)
    d.line([c, c, c + 20 * math.sin(m), c - 20 * math.cos(m)], fill=(15, 15, 15), width=2)
    d.ellipse([c - 2, c - 2, c + 2, c + 2], fill=(180, 30, 30))
    return im


def clock():
    # the ordinary platform clocks: stopped at 3:33
    clock_face(3, 33).save(OUT + "station_clock_face.png")


def code_clocks():
    """Clocks in front of the stairs of exit overpasses: one face per 5 minutes, and the block's models."""
    models = "src/main/resources/assets/backrooms/models/block/"
    base = json.load(open(models + "station_clock.json"))
    # centred on its block (the ordinary clock hangs half into the block to the west)
    for el in base["elements"]:
        el["from"][0] += 8
        el["to"][0] += 8
    base["textures"] = {"front": "#face", "back": "#face", "edge": "backrooms:block/station_sign_edge", "particle": "#face"}
    json.dump(base, open(models + "code_clock_base.json", "w"), indent=2)
    variants = {}
    os.makedirs(OUT + "code_clock", exist_ok=True)
    for t in range(144):
        clock_face(t // 12, (t % 12) * 5).save(OUT + "code_clock/%d.png" % t)
        json.dump({"parent": "backrooms:block/code_clock_base", "textures": {"face": "backrooms:block/code_clock/%d" % t}},
                  open(models + "code_clock_%d.json" % t, "w"))
        variants["time=%d" % t] = {"model": "backrooms:block/code_clock_%d" % t}
    json.dump({"variants": variants}, open("src/main/resources/assets/backrooms/blockstates/code_clock.json", "w"), indent=1)


def keypad():
    """The exit door keypad: a steel plate with a small display, 12 keys and a lamp (dark / green / red)."""
    S = 16
    for name, lamp in (("dark", (40, 42, 40)), ("green", (60, 235, 90)), ("red", (240, 50, 40))):
        im = Image.new("RGB", (S, S), (150, 154, 158))
        d = ImageDraw.Draw(im)
        d.rectangle([3, 1, 12, 14], fill=(70, 74, 78))
        d.rectangle([4, 2, 11, 4], fill=(25, 40, 30))     # display
        for r in range(4):
            for col in range(3):
                x, y = 4 + col * 3, 6 + r * 2
                d.rectangle([x, y, x + 1, y], fill=(205, 208, 210))
        d.rectangle([13, 2, 14, 3], fill=lamp)            # the lamp
        im.save(OUT + "keypad_%s.png" % name)


def shutter():
    S = 16
    im = Image.new("RGB", (S, S))
    for y in range(S):
        slat = y % 4
        base = [150, 156, 160, 132][slat]
        for x in range(S):
            n = random.randint(-4, 4)
            v = base + n
            im.putpixel((x, y), (v, v + 2, v + 4))
    im.save(OUT + "roller_shutter.png")


def gate():
    S = 16
    side = Image.new("RGB", (S, S))
    for y in range(S):
        for x in range(S):
            v = 168 + int(6 * math.sin(x * 1.3)) + random.randint(-3, 3)
            side.putpixel((x, y), (v, v + 2, v + 6))
    for x in range(S):
        side.putpixel((x, 0), (90, 94, 100))
        side.putpixel((x, S - 1), (60, 62, 66))
    side.save(OUT + "ticket_gate_side.png")
    top = side.copy()
    d = ImageDraw.Draw(top)
    d.rectangle([4, 3, 11, 9], fill=(30, 32, 36))   # card reader
    d.rectangle([5, 4, 10, 8], fill=(40, 120, 200))
    d.rectangle([6, 11, 9, 12], fill=(40, 190, 70))  # green light
    top.save(OUT + "ticket_gate_top.png")


signs()
clock()
code_clocks()
keypad()
shutter()
gate()
