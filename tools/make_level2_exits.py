"""Finds the building entrances of the Level 2 city schematic that can become the exit.

The buildings of this map are closed: a ground floor entrance (a double dark oak door, y=5) opens into a one block
deep vestibule that ends in a wall. A candidate is one leaf of such a door whose wall behind the vestibule can take a
fire door, with room behind it inside the building (no windows, no outdoors) for a 2x2 spiral staircase and the
walls around it. The staircase goes down from there into a 3x3 basement under the vestibule.
Writes src/main/resources/backrooms/level2/exits.txt: one line per candidate,
  y x z into hinge  fireDoorX fireDoorZ into side fireHinge  x,z
(schematic coordinates; x z = the dark oak door leaf, x,z at the end = the vestibule cell in front of the fire door)
Needs numpy. Run again whenever city.schem changes:
  python3 tools/make_level2_exits.py
"""
import collections, gzip, struct, os
import numpy as np

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'backrooms', 'level2')


def load_nbt(path):
    d = gzip.open(path).read()
    pos = [0]

    def r(n):
        s = d[pos[0]:pos[0] + n]
        pos[0] += n
        return s

    def rs():
        return r(struct.unpack('>H', r(2))[0]).decode('utf8', 'replace')

    def rp(t):
        if t == 1: return struct.unpack('>b', r(1))[0]
        if t == 2: return struct.unpack('>h', r(2))[0]
        if t == 3: return struct.unpack('>i', r(4))[0]
        if t == 4: return struct.unpack('>q', r(8))[0]
        if t == 5: return struct.unpack('>f', r(4))[0]
        if t == 6: return struct.unpack('>d', r(8))[0]
        if t == 7: return r(struct.unpack('>i', r(4))[0])
        if t == 8: return rs()
        if t == 9:
            et = r(1)[0]
            return [rp(et) for _ in range(struct.unpack('>i', r(4))[0])]
        if t == 10:
            o = {}
            while True:
                tt = r(1)[0]
                if tt == 0: return o
                k = rs()
                o[k] = rp(tt)
        if t == 11:
            n = struct.unpack('>i', r(4))[0]
            return list(struct.unpack('>%di' % n, r(4 * n)))
        if t == 12:
            n = struct.unpack('>i', r(4))[0]
            return list(struct.unpack('>%dq' % n, r(8 * n)))

    t = r(1)[0]
    rs()
    return rp(t)


def varints(bd):
    vals, v, sh = [], 0, 0
    for x in bd:
        v |= (x & 127) << sh
        if x & 128:
            sh += 7
        else:
            vals.append(v)
            v, sh = 0, 0
    return np.array(vals, dtype=np.int32)


D = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
NAME = {v: k for k, v in D.items()}
Y = 5  # you stand at y=5 in the street and in the vestibules


def prop(state, name):
    return state.split(name + '=')[1].split(',')[0].split(']')[0]


def main():
    s = load_nbt(os.path.join(ROOT, 'city.schem'))
    W, H, L = s['Width'], s['Height'], s['Length']
    pal = {v: k for k, v in s['Palette'].items()}
    a = varints(s['BlockData']).reshape(H, L, W)
    base = {k: v.split('[')[0].split(':')[1] for k, v in pal.items()}

    def b(x, y, z):
        if not (0 <= x < W and 0 <= z < L): return 'air'
        return base[a[y, z, x]]

    def solid_wall(x, z):
        return all(b(x, y, z) not in ('air', 'snow') and 'glass' not in b(x, y, z) and not b(x, y, z).endswith('door')
                   for y in (Y, Y + 1))

    def inside(x, z):
        # inside the building: its raised floor at y=5, and no window or open air at the height of the stairwell top
        if b(x, Y, z) in ('air', 'snow'): return False
        return all('glass' not in b(x, y, z) and 'pane' not in b(x, y, z) for y in range(Y, Y + 4))

    out = []
    for z, x in zip(*np.where(np.vectorize(lambda k: base[k] == 'dark_oak_door')(a[Y]))):
        st = pal[a[Y, z, x]]
        if prop(st, 'half') != 'lower': continue
        f = prop(st, 'facing')
        ix, iz = D[f]
        vx, vz = x + ix, z + iz          # vestibule
        wx, wz = x + 2 * ix, z + 2 * iz  # wall behind it: the fire door
        if b(vx, Y, vz) != 'air' or b(vx, Y + 1, vz) != 'air' or not solid_wall(wx, wz): continue
        for sd, (sx, sz) in D.items():
            if (sx, sz) in ((ix, iz), (-ix, -iz)): continue
            ok = True
            for d in range(1, 4):
                for o in range(-1, 3):
                    if not inside(wx + d * ix + o * sx, wz + d * iz + o * sz): ok = False
            if not ok: continue
            left = (iz, -ix)  # left of someone looking in the door's direction
            hinge = 'right' if (sx, sz) == left else 'left'
            out.append('%d %d %d %s %s %d %d %s %s %s %d,%d' % (Y, x, z, f, prop(st, 'hinge'), wx, wz, f, sd, hinge, vx, vz))
            break
    with open(os.path.join(ROOT, 'exits.txt'), 'w') as fh:
        fh.write('\n'.join(out) + '\n')
    print(len(out), 'exit candidates')


if __name__ == '__main__':
    main()
