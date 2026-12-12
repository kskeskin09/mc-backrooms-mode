"""Finds the apartment doors of the Level 2 city schematic that can become the exit.

A candidate is a ground floor spruce door whose one side is a closed apartment (rooms reachable only through
this door) and whose other side is a public corridor (contains another kind of door, e.g. the dark oak stairwell
door). The buildings of this map are closed (their entrances end in a wall), so the flat gets its own front door in
the outside wall (a wall block with open ground in front of it for two steps); that is the x z into hinge below.
The apartment also needs a windowless 2x2 room (the bathroom) behind its own door: that room becomes the
top of the spiral stairwell down to the basement.
Writes src/main/resources/backrooms/level2/exits.txt: one line per candidate,
  y x z into hinge  roomDoorX roomDoorZ roomInto roomSide roomHinge  x,z x,z ...
(schematic coordinates; the x,z list = the apartment's floor cells)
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


FLOOR_Y = 6  # only ground floor flats: the stairwell goes down from there into a basement


def bathroom(a, pal, base, y, cells, entrance):
    """A windowless 2x2 room inside the flat, behind its own spruce door: (doorX, doorZ, into, side, hinge) or None."""
    for (cx, cz) in sorted(cells):
        for d, (dx, dz) in D.items():
            x, z = cx + dx, cz + dz
            if (x, z) in cells or (x, z) == entrance: continue
            st = pal[a[y, z, x]]
            if base[a[y, z, x]] != 'spruce_door' or prop(st, 'half') != 'lower': continue
            r1, r2 = (x + dx, z + dz), (x + 2 * dx, z + 2 * dz)
            if r1 not in cells or r2 not in cells or (x + 3 * dx, z + 3 * dz) in cells: continue
            for sd, (sx, sz) in D.items():
                if (sx, sz) in ((dx, dz), (-dx, -dz)): continue
                room = {r1, r2, (r1[0] + sx, r1[1] + sz), (r2[0] + sx, r2[1] + sz)}
                if not room <= cells: continue
                # closed: every neighbour outside the 2x2 is a wall (not walkable, not glass), except the door
                closed = True
                for (rx, rz) in room:
                    for (ex, ez) in D.values():
                        q = (rx + ex, rz + ez)
                        if q in room or q == (x, z): continue
                        if q in cells: closed = False
                        for yy in (y, y + 1, y + 2):
                            if 'glass' in base[a[yy, q[1], q[0]]] or base[a[yy, q[1], q[0]]] == 'air': closed = False
                if closed:
                    return x, z, d, sd, prop(st, 'hinge')
    return None


def facade(a, base, y, cells, room):
    """A wall block of the flat's outside wall that can become its front door: (x, z, into, hinge) or None.
    In front of it there must be open ground for two steps up (outside floor y - 2, flat floor y - 1)."""
    H = a.shape[0]
    rd = (room[0], room[1])
    best = None
    for (cx, cz) in sorted(cells):
        for d, (dx, dz) in D.items():
            wx, wz = cx + dx, cz + dz
            if (wx, wz) in cells or (wx, wz) == rd: continue
            if abs(wx - rd[0]) + abs(wz - rd[1]) <= 3: continue
            nw = [base[a[yy, wz, wx]] for yy in (y, y + 1, y + 2)]
            if any(n == 'air' or 'glass' in n or n.endswith('door') or n.endswith('trapdoor') for n in nw): continue
            ok = True
            for k in (1, 2):
                ox, oz = wx + dx * k, wz + dz * k
                if not (0 <= ox < a.shape[2] and 0 <= oz < a.shape[1]): ok = False; break
                if base[a[y - 3, oz, ox]] in ('air', 'snow'): ok = False
                if any(base[a[yy, oz, ox]] not in ('air', 'snow') for yy in range(y - 2, y + 3)): ok = False
                # and its neighbours along the wall are free too, so the steps don't jut into anything
            if not ok: continue
            # stand straight in front: prefer the middle of a wall (both wall neighbours also wall)
            score = sum(1 for (sx, sz) in ((dz, dx), (-dz, -dx)) if base[a[y, wz + sz, wx + sx]] not in ('air',) and 'glass' not in base[a[y, wz + sz, wx + sx]])
            if best is None or score > best[0]:
                best = (score, (wx, wz, OPP[d], 'left'))
    return None if best is None else best[1]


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
    for y in (FLOOR_Y,):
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
            cellset = set(zip(xx.tolist(), zz.tolist()))
            room = bathroom(a, pal, base, y, cellset, (x, z))
            if room is None: continue
            front = facade(a, base, y, cellset, room)
            if front is None: continue
            out.append('%d %d %d %s %s %d %d %s %s %s %s' % (y, *front, *room,
                                              ' '.join('%d,%d' % c for c in zip(xx.tolist(), zz.tolist()))))
    with open(os.path.join(ROOT, 'exits.txt'), 'w') as fh:
        fh.write('\n'.join(out) + '\n')
    print(len(out), 'exit candidates; by floor y:', sorted(collections.Counter(int(o.split()[0]) for o in out).items()))


if __name__ == '__main__':
    main()
