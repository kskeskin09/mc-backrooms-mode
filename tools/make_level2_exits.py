"""Finds the apartment doors of the Level 2 city schematic that can become the exit.

A candidate is a spruce door whose one side is a closed apartment (rooms reachable only through this door)
and whose other side is a public corridor (contains another kind of door, e.g. the dark oak stairwell door).
Writes src/main/resources/backrooms/level2/exits.txt: one line per candidate,
  y x z into hinge  x,z x,z ...   (the apartment's floor cells, schematic coordinates)
Needs numpy and scipy. Run again whenever city.schem changes:
  python3 tools/make_level2_exits.py
"""
import collections, gzip, struct, os
import numpy as np
from scipy import ndimage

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


PASS = set('''air light snow cobweb lever stone_button oak_button birch_button dark_oak_button mangrove_button warped_button
pale_oak_button polished_blackstone_button oak_wall_sign birch_wall_sign jungle_wall_sign tall_grass short_grass
small_dripleaf spruce_sapling hanging_roots stone_pressure_plate heavy_weighted_pressure_plate
polished_blackstone_pressure_plate redstone_wire redstone_wall_torch soul_wall_torch rail ladder gray_carpet cyan_carpet
sweet_berry_bush torchflower_crop dead_brain_coral dead_horn_coral dead_brain_coral_fan dead_bubble_coral_fan
dead_fire_coral_fan gray_candle black_candle iron_chain'''.split())
D = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


def prop(state, name):
    return state.split(name + '=')[1].split(',')[0].split(']')[0]


def main():
    s = load_nbt(os.path.join(ROOT, 'city.schem'))
    W, H, L = s['Width'], s['Height'], s['Length']
    pal = {v: k for k, v in s['Palette'].items()}
    a = varints(s['BlockData']).reshape(H, L, W)
    base = {k: v.split('[')[0].split(':')[1] for k, v in pal.items()}
    maxk = max(pal) + 1
    passable = np.zeros(maxk, bool)
    door = np.zeros(maxk, np.int8)
    for k, v in pal.items():
        n = base[k]
        if n in PASS: passable[k] = True
        if n == 'snow' and prop(v, 'layers') not in ('1', '2'): passable[k] = False
        if n.endswith('_door') and n != 'iron_door': door[k] = 2 if n == 'spruce_door' else 1
    out = []
    for y in range(1, H - 1):
        lo, hi = a[y], a[y + 1]
        dl = door[lo]
        open_ = (passable[lo] & passable[hi]) | (dl == 1)
        lab, n = ndimage.label(open_)
        sizes = np.bincount(lab.ravel())
        pub = np.zeros(n + 1, bool)
        pub[np.unique(lab[dl == 1])] = True
        pub[sizes > 3000] = True
        pub[0] = False
        edges = []
        for z, x in zip(*np.where(dl == 2)):
            st = pal[lo[z, x]]
            if prop(st, 'half') != 'lower' or not (1 <= z < L - 1 and 1 <= x < W - 1): continue
            dx, dz = D[prop(st, 'facing')]
            p, q = lab[z - dz, x - dx], lab[z + dz, x + dx]
            if p and q and p != q: edges.append((int(p), int(q), int(x), int(z), st))
        par = list(range(n + 1))

        def f(i):
            while par[i] != i:
                par[i] = par[par[i]]
                i = par[i]
            return i

        for p, q, *_ in edges:
            if not pub[p] and not pub[q]: par[f(p)] = f(q)
        groups = collections.defaultdict(list)
        for c in range(1, n + 1):
            if not pub[c]: groups[f(c)].append(c)
        gdoors = collections.defaultdict(list)
        for e in edges:
            p, q = e[0], e[1]
            if pub[p] != pub[q]: gdoors[f(q if pub[p] else p)].append(e)
        for g, ds in gdoors.items():
            if len(ds) != 1: continue
            p, q, x, z, st = ds[0]
            cells = np.isin(lab, groups[g])
            size = int(cells.sum())
            if not (20 <= size <= 500): continue
            fa = prop(st, 'facing')
            dx, dz = D[fa]
            into = fa if not pub[lab[z + dz, x + dx]] else OPP[fa]
            zz, xx = np.where(cells)
            out.append('%d %d %d %s %s %s' % (y, x, z, into, prop(st, 'hinge'),
                                              ' '.join('%d,%d' % c for c in zip(xx.tolist(), zz.tolist()))))
    with open(os.path.join(ROOT, 'exits.txt'), 'w') as fh:
        fh.write('\n'.join(out) + '\n')
    print(len(out), 'exit candidates; by floor y:', sorted(collections.Counter(int(o.split()[0]) for o in out).items()))


if __name__ == '__main__':
    main()
