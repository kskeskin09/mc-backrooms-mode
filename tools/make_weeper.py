"""Texture of the Weeping (Kerem's design): pitch black body, a mask a shade lighter over the face, three pale eyes.
Writes src/main/resources/assets/backrooms/textures/entity/weeper.png (128x64, layout of WeeperModel.createLayer).
With --preview OUT.png it also draws the posed model (front and three-quarter view) for a quick look.
Run: python3 tools/make_weeper.py [--preview out.png]   (needs numpy and Pillow)
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/backrooms/textures/entity/weeper.png')
W, H = 128, 64
BODY = (11, 11, 12)
MASK = (30, 30, 32)
EYE = (222, 222, 216)

# cubes as in WeeperModel: name, texOffs u, v, size w, h, d, box origin (x, y, z), pivot, mirror
CUBES = [
    ('head', 0, 0, 8, 10, 8, (-4, -10, -4), (0, -14, 0)),
    ('body', 32, 0, 8, 16, 4, (-4, 0, -2), (0, -14, 0)),
    ('right_leg', 0, 20, 4, 22, 4, (-2, 0, -2), (-2, 2, 0)),
    ('left_leg', 16, 20, 4, 22, 4, (-2, 0, -2), (2, 2, 0)),
    ('right_arm', 56, 0, 3, 20, 3, (-2, -1.5, -1.5), (-5, -12.5, 0)),
    ('left_arm', 68, 0, 3, 20, 3, (-1, -1.5, -1.5), (5, -12.5, 0)),
    ('right_lower_arm', 80, 0, 3, 17, 3, (-1.5, -1, -1.5), (-5, -6, 0)),
    ('left_lower_arm', 92, 0, 3, 17, 3, (-1.5, -1, -1.5), (5, -6, 0)),
]
# the pose of WeeperModel.setupAnim (standing still): xRot, yRot, zRot
POSE = {
    'head': (0.25, 0, 0.12),
    'right_arm': (-1.45, -0.12, 0.08), 'left_arm': (-1.35, 0.18, -0.06),
    'right_lower_arm': (-1.05, -0.35, 0.12), 'left_lower_arm': (-1.15, 0.4, -0.1),
}


def texture():
    rng = np.random.default_rng(3)
    img = np.zeros((H, W, 4), np.uint8)
    for name, u, v, w, h, d, _, _ in CUBES:
        # the cube's area: (2d + 2w) x (d + h); a faint grain so it isn't flat black
        for y in range(v, v + d + h):
            for x in range(u, u + 2 * d + 2 * w):
                if y < v + d and not (u + d <= x < u + d + 2 * w):
                    continue
                n = int(rng.integers(-3, 4))
                img[y, x] = (BODY[0] + n, BODY[1] + n, BODY[2] + n, 255)
    # the face: front of the head at (u + d, v + d), 8 x 10
    fx, fy = 0 + 8, 0 + 8
    for y in range(1, 9):
        for x in range(1, 7):
            if (y in (1, 8)) and x in (1, 6):
                continue  # rounded corners of the mask
            n = int(rng.integers(-2, 3))
            img[fy + y, fx + x] = (MASK[0] + n, MASK[1] + n, MASK[2] + n, 255)
    # three eyes: one on the forehead, two below it
    for (x, y) in ((3, 2), (4, 2), (1, 4), (2, 4), (5, 4), (6, 4)):
        img[fy + y, fx + x] = EYE + (255,)
    return img


def rot(xr, yr, zr):
    cx, sx, cy, sy, cz, sz = math.cos(xr), math.sin(xr), math.cos(yr), math.sin(yr), math.cos(zr), math.sin(zr)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def faces(tex):
    """Every texel of every cube face as a quad: (4 corners in model space, colour, normal)."""
    out = []
    for name, u, v, w, h, d, o, piv in CUBES:
        R = rot(*POSE.get(name, (0, 0, 0)))
        x0, y0, z0 = o
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        # (texture origin, size, corner function(s, t) -> point, normal); s along texture x, t along texture y
        defs = [
            ((u + d, v + d), (w, h), lambda s, t: (x1 - s, y0 + t, z0), (0, 0, -1)),          # front (north, -z)
            ((u + 2 * d + w, v + d), (w, h), lambda s, t: (x0 + s, y0 + t, z1), (0, 0, 1)),   # back
            ((u, v + d), (d, h), lambda s, t: (x1, y0 + t, z1 - s), (1, 0, 0)),               # +x side
            ((u + d + w, v + d), (d, h), lambda s, t: (x0, y0 + t, z0 + s), (-1, 0, 0)),      # -x side
            ((u + d, v), (w, d), lambda s, t: (x1 - s, y0, z1 - t), (0, -1, 0)),              # top
            ((u + d + w, v), (w, d), lambda s, t: (x1 - s, y1, z0 + t), (0, 1, 0)),           # bottom
        ]
        for (tu, tv), (sw, sh), f, nrm in defs:
            n = R @ np.array(nrm, float)
            for t in range(int(sh)):
                for s in range(int(sw)):
                    c = tex[tv + t, tu + s]
                    pts = [np.array(f(a, b), float) for a, b in ((s, t), (s + 1, t), (s + 1, t + 1), (s, t + 1))]
                    pts = [R @ p + np.array(piv, float) for p in pts]
                    out.append((pts, tuple(int(k) for k in c[:3]), n))
    return out


def preview(tex, path):
    quads = faces(tex)
    views = [0.0, 0.75, 1.5708]  # yaw of the camera: front, three-quarter, side
    scale, w, h = 9, 1350, 560
    img = Image.new('RGB', (w, h), (92, 92, 96))
    dr = ImageDraw.Draw(img)
    light = np.array([0.4, -0.7, -0.6]); light /= np.linalg.norm(light)
    for vi, yaw in enumerate(views):
        cy, sy = math.cos(yaw), math.sin(yaw)
        Ry = np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])
        ox, oy = 225 + vi * 450, 300
        items = []
        for pts, col, n in quads:
            p2 = [Ry @ p for p in pts]
            nn = Ry @ n
            if nn[2] > 0.01:  # facing away from the camera (camera looks along +z at the model's front, -z)
                continue
            depth = sum(p[2] for p in p2) / 4
            shade = 0.55 + 0.45 * max(0.0, float(-(light @ nn)))
            c = tuple(min(255, int(k * shade + (6 if k < 40 else 0))) for k in col)
            if col == (222, 222, 216):
                c = col  # eyes stay bright
            items.append((depth, [(ox + p[0] * scale, oy + p[1] * scale) for p in p2], c))
        items.sort(key=lambda it: -it[0])
        for _, poly, c in items:
            dr.polygon(poly, fill=c, outline=c)
        # a player (1.8 blocks) for scale, as a grey outline beside it
    for vi in range(3):
        ox = 225 + vi * 450 + 120
        dr.rectangle([ox, 300 + 24 * scale - 28.8 * scale, ox + 8 * scale * 0.5, 300 + 24 * scale], outline=(150, 150, 150))
    dr.text((10, 10), 'Weeping: 3 blocks tall (grey box = player height, 1.8 blocks)', fill=(220, 220, 220))
    img.save(path)


tex = texture()
Image.fromarray(tex, 'RGBA').save(OUT)
# the glowing eyes (Kerem): only the eye pixels, drawn full bright on top (EyesLayer)
eyes = np.zeros_like(tex)
mask = np.all(tex[:, :, :3] == np.array(EYE, np.uint8), axis=2)
eyes[mask] = EYE + (255,)
Image.fromarray(eyes, 'RGBA').save(OUT.replace('weeper.png', 'weeper_eyes.png'))
if '--preview' in sys.argv:
    preview(tex, sys.argv[sys.argv.index('--preview') + 1])
print('ok')
