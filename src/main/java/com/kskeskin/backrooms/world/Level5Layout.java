package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure (Minecraft-independent) layout of Level 5, the metro tunnels (Kerem's granite tunnel sample).
 *
 * <h2>Tunnels</h2>
 * Like Level 3, the tunnels follow a jittered grid: row j runs east-west at z = {@link #rowZ}(j), column i runs
 * north-south at x = {@link #colX}(i), about {@link #CELL} (250) blocks apart. Where they meet is a junction (a node);
 * the stretch between two neighbouring nodes is a tunnel (an edge), open or solid rock. Edges are open more often than
 * in Level 3, so most junctions are forks (3 ways) or crossings (4 ways); every node has at least two tunnels.
 * Some tunnels bend gently to one side and back ({@link #bow}): the centre line moves up to {@link #MAX_BOW} blocks
 * sideways in the middle of the tunnel, smoothly (sin^2), and is straight again at both ends.
 *
 * <h2>Cross-section</h2>
 * Kerem: 9 wide. Offsets across the tunnel run -5..5 (-5/+5 walls), the "-" side is north (rows) or west (columns):
 * <pre>
 *  -4       -3 .. 3                                            4
 *  gravel   track: slab anvil slab slab slab anvil slab   gravel
 * </pre>
 * Where there is a door (the arrival: Level 4's red fire door, never opens; the exits: STAFF door, green EXIT light
 * above it) the tunnel gets 2 wider on the "-" side ({@link #WIDEN} blocks before the ledge on both ends): a raised
 * ledge (granite, iron railing, a step at each end) with the door in the wall behind it (offsets -6 / -5, wall -7).
 * Heights: stone y0-1, gravel y2, rails/sleepers y3 (where you walk), ledge block y3. Air above the gravel:
 * 8 high in the middle, stepping down to 7 and 6 towards the walls (granite stairs make the steps an arch).
 * Wall lamps (caged bulkhead lamps, dim reddish light) on both walls on the 4th block above where you walk (y7), every
 * {@link #LAMP_STEP} blocks per wall, staggered, so there is one every 5 blocks along the tunnel.
 *
 * <h2>Exits</h2>
 * Some straight tunnels have an exit: a STAFF door in the ledge-side wall with a green EXIT light above. None inside the
 * 500x500 square around the arrival. Behind it a granite corridor with two lamps and five STAFF exits.
 */
public final class Level5Layout {
	public static final int CELL = 250;
	public static final int JITTER = 40;
	/** Interior offsets -HALF..HALF; walls at +-(HALF + 1). */
	public static final int HALF = 4;
	public static final int MAX_BOW = 14;
	/** Chance that a tunnel bends. */
	public static final double BOW_CHANCE = 0.3;
	public static final double OPEN = 0.75;

	public static final int BED_Y = 2;
	public static final int TRACK_Y = 3;
	/** Standing on the ledge: feet at y4. */
	public static final int LEDGE_WALK_Y = 4;
	/** Kerem (2026-12-17): the lamps sit on the 4th block above where you walk (sleepers/rails at y3 -> y4 is the 1st). */
	public static final int LAMP_Y = 7;
	public static final int TOP = 15;
	public static final int LAMP_STEP = 10;
	/** Air above the gravel by |offset| 0..5. */
	private static final int[] AIR_HEIGHT = {8, 8, 8, 7, 6};
	/** At a door the tunnel is 2 wider on the ledge side, from this many blocks before the ledge's steps (Kerem: 3-4). */
	public static final int WIDEN = 4;

	/** Chance that a straight tunnel (outside the exit-free square) has an exit: 1/7 of the straight ones = 1 in 10 of all tunnels (Kerem). */
	public static final double EXIT_CHANCE = 0.143;
	public static final int EXIT_FREE_HALF = 250;
	public static final int LEDGE_HALF = 4;
	public static final int ARRIVAL_LEDGE_HALF = 6;
	public static final int ROOM_DEPTH = 15;
	public static final int ROOM_HEIGHT = 4;
	private static final int ROOM_MIDDLE = (ROOM_DEPTH + 1) / 2;

	private static boolean sideExit(int depth) {
		return depth == 4 || depth == ROOM_DEPTH - 3;
	}

	private static boolean doorAt(int depth, int across) {
		return (depth == ROOM_DEPTH + 1 && across == 0) || (sideExit(depth) && Math.abs(across) == 2);
	}

	private static boolean behindDoor(int depth, int across) {
		return (depth == ROOM_DEPTH + 2 && across == 0) || (sideExit(depth) && Math.abs(across) == 3);
	}

	private final long seed;

	public Level5Layout(long seed) {
		this.seed = seed;
	}

	public long seed() {
		return seed;
	}

	// ---------------------------------------------------------------- hashing

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
		z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
		return z ^ (z >>> 31);
	}

	private long hash(long a, long b, long salt) {
		return mix(seed ^ 0x5E770L ^ mix(a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L));
	}

	private double chance(long a, long b, long salt) {
		return (hash(a, b, salt) >>> 11) * 0x1.0p-53;
	}

	// ---------------------------------------------------------------- grid

	public int rowZ(long j) {
		return (int) (j * CELL) + (int) Math.floorMod(hash(j, 0, 1), 2 * JITTER + 1) - JITTER;
	}

	public int colX(long i) {
		return (int) (i * CELL) + (int) Math.floorMod(hash(i, 0, 2), 2 * JITTER + 1) - JITTER;
	}

	public static final int H = 0, V = 1;

	private boolean rawOpen(int kind, long i, long j) {
		if (kind == H && i == 0 && j == 0) return true;   // the arrival tunnel
		return chance(i, j, kind == H ? 11 : 12) < OPEN;
	}

	private static long[][] edgesAt(long i, long j) {
		return new long[][]{{H, i, j}, {H, i - 1, j}, {V, i, j}, {V, i, j - 1}};
	}

	private boolean forcedBy(long ni, long nj, int kind, long i, long j) {
		long[][] es = edgesAt(ni, nj);
		int deg = 0;
		for (long[] e : es) if (rawOpen((int) e[0], e[1], e[2])) deg++;
		if (deg >= 2) return false;
		long[][] order = es.clone();
		java.util.Arrays.sort(order, java.util.Comparator.comparingLong(e -> hash(ni * 4 + e[0] * 2 + (e[1] - ni) + 7, nj * 4 + (e[2] - nj) + 3, 13)));
		int need = 2 - deg;
		for (long[] e : order) {
			if (need <= 0) break;
			if (rawOpen((int) e[0], e[1], e[2])) continue;
			if (e[0] == kind && e[1] == i && e[2] == j) return true;
			need--;
		}
		return false;
	}

	public boolean open(int kind, long i, long j) {
		if (rawOpen(kind, i, j)) return true;
		long bi = kind == H ? i + 1 : i, bj = kind == H ? j : j + 1;
		return forcedBy(i, j, kind, i, j) || forcedBy(bi, bj, kind, i, j);
	}

	public int degree(long i, long j) {
		int d = 0;
		for (long[] e : edgesAt(i, j)) if (open((int) e[0], e[1], e[2])) d++;
		return d;
	}

	/** Sideways bend of tunnel (kind, i, j) in its middle (0 = straight). */
	public int bow(int kind, long i, long j) {
		if (kind == H && i == 0 && j == 0) return 0;
		if (chance(i, j, kind == H ? 15 : 16) >= BOW_CHANCE) return 0;
		Random rnd = new Random(hash(i, j, kind == H ? 17 : 18));
		int a = 6 + rnd.nextInt(MAX_BOW - 5);
		return rnd.nextBoolean() ? a : -a;
	}

	/** Start / end of tunnel (kind, i, j) along its axis (node centres). */
	public int start(int kind, long i, long j) {
		return kind == H ? colX(i) : rowZ(j);
	}

	public int end(int kind, long i, long j) {
		return kind == H ? colX(i + 1) : rowZ(j + 1);
	}

	/** The cross-axis coordinate of the centre line of tunnel (kind, i, j) at {@code along}. */
	public int centre(int kind, long i, long j, int along) {
		int base = kind == H ? rowZ(j) : colX(i);
		int a = bow(kind, i, j);
		if (a == 0) return base;
		int s = start(kind, i, j), e = end(kind, i, j);
		double t = Math.max(0.0, Math.min(1.0, (along - s) / (double) (e - s)));
		double sn = Math.sin(Math.PI * t);
		return base + (int) Math.round(a * sn * sn);
	}

	private long[] near(int v, boolean rows, int reach) {
		long c = Math.floorDiv(v + CELL / 2, CELL);
		List<Long> out = new ArrayList<>(3);
		for (long k = c - 1; k <= c + 1; k++) {
			int line = rows ? rowZ(k) : colX(k);
			if (Math.abs(v - line) <= reach) out.add(k);
		}
		long[] r = new long[out.size()];
		for (int n = 0; n < r.length; n++) r[n] = out.get(n);
		return r;
	}

	private long colIndex(int x) {
		long i = Math.floorDiv(x, CELL);
		while (colX(i) > x) i--;
		while (colX(i + 1) <= x) i++;
		return i;
	}

	private long rowIndex(int z) {
		long j = Math.floorDiv(z, CELL);
		while (rowZ(j) > z) j--;
		while (rowZ(j + 1) <= z) j++;
		return j;
	}

	/** A tunnel passing a column: which one, the offset across it and the position along it. */
	public record Pass(int kind, long i, long j, int off, int along) {
		/** Unit vector along the tunnel {dx, dz}. */
		public int[] axis() {
			return kind == H ? new int[]{1, 0} : new int[]{0, 1};
		}
	}

	/** Tunnels whose cross-section (walls included, |off| <= HALF + 1) contains column (x, z). */
	public List<Pass> passes(int x, int z) {
		List<Pass> out = new ArrayList<>(2);
		int reach = HALF + 2 + MAX_BOW;
		for (long j : near(z, true, reach)) {
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				int a = colX(k), b = colX(k + 1);
				if (x < a - HALF - 1 || x > b + HALF + 1 || !open(H, k, j)) continue;
				int off = z - centre(H, k, j, x);
				if (Math.abs(off) <= HALF + 1) out.add(new Pass(H, k, j, off, x));
			}
		}
		for (long i : near(x, false, reach)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				int a = rowZ(k), b = rowZ(k + 1);
				if (z < a - HALF - 1 || z > b + HALF + 1 || !open(V, i, k)) continue;
				int off = x - centre(V, i, k, z);
				if (Math.abs(off) <= HALF + 1) out.add(new Pass(V, i, k, off, z));
			}
		}
		return out;
	}

	private static boolean inside(Pass p) {
		return Math.abs(p.off()) <= HALF;
	}

	/** The tunnel (interior) at (x, z), preferring one that is not at a junction; null in rock. */
	public Pass tunnelAt(int x, int z) {
		Pass best = null;
		for (Pass p : passes(x, z)) {
			if (!inside(p)) continue;
			if (best == null) best = p;
		}
		return best;
	}

	/** Is (x, z) inside a tunnel or junction? */
	public boolean isTunnel(int x, int z) {
		return tunnelAt(x, z) != null;
	}

	/** Is (x, z) in a junction (inside two crossing tunnels)? */
	public boolean isJunction(int x, int z) {
		boolean h = false, v = false;
		for (Pass p : passes(x, z)) {
			if (!inside(p)) continue;
			if (p.kind() == H) h = true;
			else v = true;
		}
		return h && v;
	}

	/** Distance along the tunnel to the nearer of its two junctions. */
	public int toJunction(Pass p) {
		return Math.min(Math.abs(p.along() - start(p.kind(), p.i(), p.j())), Math.abs(end(p.kind(), p.i(), p.j()) - p.along()));
	}

	// ---------------------------------------------------------------- doors (arrival + exits)

	/**
	 * A door in the ledge-side wall of a straight tunnel: the door's lower half at (x, LEDGE_WALK_Y, z); (intoX, intoZ)
	 * points from the tunnel through the door.
	 */
	public record Exit(int kind, long i, long j, int x, int z, int intoX, int intoZ, boolean arrival) {
		public int along() {
			return kind == H ? x : z;
		}

		public int ledgeHalf() {
			return arrival ? ARRIVAL_LEDGE_HALF : LEDGE_HALF;
		}

		public int[] bottomDoor() {
			return new int[]{x + (ROOM_DEPTH + 1) * intoX, LEDGE_WALK_Y, z + (ROOM_DEPTH + 1) * intoZ};
		}

		/** Four side doors and the end door each prefer a separate stall. */
		public int destination(int px, int pz) {
			if (!atExit(px, pz)) return -1;
			int[] l = local(px, pz);
			if (l[1] == 0) return 4;
			return (l[0] == 4 ? 0 : 2) + (l[1] > 0 ? 1 : 0);
		}

		public boolean atExit(int px, int pz) {
			int[] l = local(px, pz);
			return doorAt(l[0], l[1]) || behindDoor(l[0], l[1]);
		}

		/** {depth (through the door), across} of (px, pz) relative to the door. */
		int[] local(int px, int pz) {
			int d = (px - x) * intoX + (pz - z) * intoZ;
			int a = (px - x) * intoZ + (pz - z) * intoX;
			return new int[]{d, a};
		}
	}

	public int arrivalAlong() {
		return colX(0) + 40;
	}

	/** The red fire door the players came through (in the arrival tunnel, east of node 0,0). */
	public Exit arrivalDoor() {
		return new Exit(H, 0, 0, arrivalAlong(), rowZ(0) - HALF - 3, 0, -1, true);
	}

	public int arrivalX() {
		return arrivalAlong();
	}

	public int arrivalZ() {
		return rowZ(0) - HALF - 2;
	}

	/** Spot for the n-th arriving player: side by side on the ledge in front of the door, facing the tracks. */
	private static final int[] ARRIVAL_ORDER = {0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5};

	public int[] arrival(int n) {
		if (n < ARRIVAL_ORDER.length) return new int[]{arrivalAlong() + ARRIVAL_ORDER[n], arrivalZ(), LEDGE_WALK_Y};
		// more than eleven: down on the gravel in front of the ledge
		int k = n - ARRIVAL_ORDER.length;
		return new int[]{arrivalAlong() - 5 + k % 11, rowZ(0) - HALF, TRACK_Y};
	}

	/** Facing south, towards the tracks (yaw 0). */
	public static final float ARRIVAL_YAW = 0.0F;

	/** The exit of tunnel (kind, i, j), or null. Only straight tunnels have one. */
	public Exit exit(int kind, long i, long j) {
		if (kind == H && i == 0 && j == 0) return null;
		if (!open(kind, i, j) || bow(kind, i, j) != 0 || chance(i, j, kind == H ? 21 : 22) >= EXIT_CHANCE) return null;
		Random rnd = new Random(hash(i, j, kind == H ? 23 : 24));
		int a = start(kind, i, j), b = end(kind, i, j);
		int p = a + 60 + rnd.nextInt(Math.max(1, b - a - 120));
		Exit e = kind == H
				? new Exit(H, i, j, p, rowZ(j) - HALF - 3, 0, -1, false)
				: new Exit(V, i, j, colX(i) - HALF - 3, p, -1, 0, false);
		if (Math.abs(e.x() - arrivalX()) < EXIT_FREE_HALF && Math.abs(e.z() - arrivalZ()) < EXIT_FREE_HALF) return null;
		return e;
	}

	/** Doors (exits and the arrival door) whose ledge or room might reach (x, z). */
	public List<Exit> doorsNear(int x, int z) {
		List<Exit> out = new ArrayList<>(2);
		int reach = HALF + ROOM_DEPTH + 8;
		int alongReach = ARRIVAL_LEDGE_HALF + WIDEN + 2;
		for (long j : near(z, true, reach)) {
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				Exit e = k == 0 && j == 0 ? arrivalDoor() : exit(H, k, j);
				if (e != null && Math.abs(e.x() - x) <= alongReach) out.add(e);
			}
		}
		for (long i : near(x, false, reach)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				Exit e = exit(V, i, k);
				if (e != null && Math.abs(e.z() - z) <= alongReach) out.add(e);
			}
		}
		return out;
	}

	public Exit exitWithDoor(int x, int z) {
		for (Exit e : doorsNear(x, z)) if (!e.arrival() && e.x() == x && e.z() == z) return e;
		return null;
	}

	public Exit exitWithBottomDoor(int x, int z) {
		for (Exit e : doorsNear(x, z)) {
			if (e.arrival()) continue;
			int[] l = e.local(x, z);
			if (doorAt(l[0], l[1])) return e;
		}
		return null;
	}

	/** The exit whose room (past the first door) contains (x, z), or null. */
	public Exit roomAt(int x, int z) {
		for (Exit e : doorsNear(x, z)) {
			if (e.arrival()) continue;
			int[] l = e.local(x, z);
			if ((l[0] >= 1 && l[0] <= ROOM_DEPTH && Math.abs(l[1]) <= 1) || e.atExit(x, z)) return e;
		}
		return null;
	}

	public Exit nearestExit(int x, int z, int cells) {
		long ci = colIndex(x), cj = rowIndex(z);
		Exit best = null;
		long bestD = Long.MAX_VALUE;
		for (long i = ci - cells; i <= ci + cells; i++) {
			for (long j = cj - cells; j <= cj + cells; j++) {
				for (int kind = H; kind <= V; kind++) {
					Exit e = exit(kind, i, j);
					if (e == null) continue;
					long d = (long) (e.x() - x) * (e.x() - x) + (long) (e.z() - z) * (e.z() - z);
					if (d < bestD) {
						bestD = d;
						best = e;
					}
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- columns

	/** Cell kinds (low 2 bits of a cell = direction 0 N, 1 E, 2 S, 3 W). */
	public static final int AIR = 0, STONE = 1, GRAVEL = 2, GRANITE = 3, RAIL = 4, SLEEPER = 5, PLANK = 6, BARS = 7,
			STEP = 8, ROOF_STEP = 9, LAMP = 10, EXIT_LIGHT = 11, STAFF_LOWER = 12, STAFF_UPPER = 13, FIRE_LOWER = 14,
			FIRE_UPPER = 15,
			/** An invisible weak light over the middle of the tunnel (Kerem: the lamps should light it as far as the rails). */
			FILL_LIGHT = 17;

	public static int cell(int kind, int dir) {
		return kind << 2 | dir;
	}

	public static int kindOf(int cell) {
		return cell >> 2;
	}

	public static int dirOf(int cell) {
		return cell & 3;
	}

	private static final int N = 0, E = 1, S = 2, W = 3;

	private static int dirOf(int dx, int dz) {
		return dx > 0 ? E : dx < 0 ? W : dz > 0 ? S : N;
	}

	/** Fills {@code col} (y 0..TOP) with the cells of column (x, z). */
	public void column(int x, int z, int[] col) {
		for (int y = 0; y <= TOP; y++) col[y] = cell(y < BED_Y ? STONE : GRANITE, 0);
		List<Pass> ps = passes(x, z);
		boolean h = false, v = false;
		int height = 0;
		for (Pass p : ps) {
			if (!inside(p)) continue;
			if (p.kind() == H) h = true;
			else v = true;
			height = Math.max(height, AIR_HEIGHT[Math.abs(p.off())]);
		}
		boolean junction = h && v;
		if (height > 0) {
			col[BED_Y] = cell(GRAVEL, 0);
			for (int y = TRACK_Y; y <= BED_Y + height; y++) col[y] = cell(AIR, 0);
			// tracks (crossing in a junction)
			boolean rail = false, sleeper = false, plank = false;
			int railDir = N;
			for (Pass p : ps) {
				if (!inside(p)) continue;
				int c = p.off() + 3;
				if (c < 0 || c > 6) continue;
				boolean row = Math.floorMod(p.along(), 2) == 0;
				if (c == 1 || c == 5) {
					rail = true;
					railDir = p.kind() == H ? E : N;
					if (row) plank = true;
				} else if (row) {
					sleeper = true;
				}
			}
			if (rail) col[TRACK_Y] = cell(RAIL, railDir);
			else if (sleeper) col[TRACK_Y] = cell(SLEEPER, 0);
			if (plank) col[BED_Y] = cell(PLANK, 0);
			if (!junction) {
				Pass p = null;
				for (Pass q : ps) if (inside(q)) p = q;
				int off = Math.abs(p.off());
				// the arch: an upside-down granite stair where the roof steps down towards the wall
				if (off == 3 || off == 4) {
					int out = p.off() < 0 ? (p.kind() == H ? N : W) : (p.kind() == H ? S : E);
					col[BED_Y + height + 1] = cell(ROOF_STEP, out);
				}
				lamp(p, x, z, col);
			}
		}
		doors(x, z, col);
	}

	/** Wall lamps: on both walls, every LAMP_STEP, the two walls half a step apart; none near junctions or doors. */
	private void lamp(Pass p, int x, int z, int[] col) {
		int side = p.off() == HALF ? 1 : p.off() == -HALF ? -1 : 0;
		if (p.off() == 0 && toJunction(p) >= HALF + 4 && Math.floorMod(p.along(), LAMP_STEP / 2) == 0
				&& kindOf(col[LAMP_Y + 2]) == AIR) {
			// weak fill light over the rails: the lamps' light reaches across, faint but far
			col[LAMP_Y + 2] = cell(FILL_LIGHT, 0);
			return;
		}
		if (side == 0 || toJunction(p) < HALF + 4) return;
		if (Math.floorMod(p.along() - (side > 0 ? LAMP_STEP / 2 : 0), LAMP_STEP) != 0) return;
		if (side < 0) {
			for (Exit e : doorsNear(x, z)) {
				if (e.kind() == p.kind() && e.i() == p.i() && e.j() == p.j() && Math.abs(p.along() - e.along()) <= e.ledgeHalf() + WIDEN + 1) {
					return;   // no lamps along the ledge (the arrival door gets its own, the exits the EXIT light)
				}
			}
		}
		// the wall behind it must really be wall
		int wx = p.kind() == H ? x : x + side, wz = p.kind() == H ? z + side : z;
		Pass q = tunnelAt(wx, wz);
		if (q != null) return;
		int facing = p.kind() == H ? (side < 0 ? S : N) : (side < 0 ? E : W);
		col[LAMP_Y] = cell(LAMP, facing);
	}

	/** Ledge, doors, EXIT light and the exit corridor. */
	private void doors(int x, int z, int[] col) {
		for (Exit e : doorsNear(x, z)) {
			int[] l = e.local(x, z);
			int d = l[0], a = l[1];
			int lh = e.ledgeHalf();
			int into = dirOf(e.intoX(), e.intoZ());
			int alongDir = e.kind() == H ? E : S;
			// a = position along the tunnel relative to the door (sign: +x or +z)
			int along = e.kind() == H ? x - e.x() : z - e.z();
			if ((d == -1 || d == -2) && Math.abs(along) <= lh + WIDEN) {
				// the widening: 2 more blocks on this side, 6 high, granite floor at the level of the gravel
				for (int y = TRACK_Y; y < TRACK_Y + 6; y++) col[y] = cell(AIR, 0);
				col[BED_Y] = cell(GRANITE, 0);
				if (d == -1) col[TRACK_Y + 6] = cell(ROOF_STEP, into);
				// ledge: d=-1 walkway against the wall, d=-2 railing side
				if (Math.abs(along) <= lh) {
					col[TRACK_Y] = cell(GRANITE, 0);
					if (d == -2) col[LEDGE_WALK_Y] = cell(BARS, e.kind() == H ? E : N);
				} else if (Math.abs(along) == lh + 1) {
					col[TRACK_Y] = cell(STEP, along < 0 ? alongDir : (alongDir + 2) % 4);
				}
				// over the arrival door: one wall lamp (above the heads of the players standing there)
				if (e.arrival() && d == -1 && along == 0) col[LEDGE_WALK_Y + 3] = cell(LAMP, (into + 2) % 4);
				continue;
			}
			// the gravel strip next to the widening: no roof step there, the roof runs on flat over the ledge
			if (d == -3 && Math.abs(along) <= lh + WIDEN && kindOf(col[TRACK_Y + 6]) == ROOF_STEP) col[TRACK_Y + 6] = cell(GRANITE, 0);
			if (d == 0 && along == 0) {
				int lower = e.arrival() ? FIRE_LOWER : STAFF_LOWER, upper = e.arrival() ? FIRE_UPPER : STAFF_UPPER;
				col[LEDGE_WALK_Y] = cell(lower, into);
				col[LEDGE_WALK_Y + 1] = cell(upper, into);
				if (!e.arrival()) col[LEDGE_WALK_Y + 2] = cell(EXIT_LIGHT, (into + 2) % 4);
				continue;
			}
			if (e.arrival()) continue;
			if (d >= 1 && d <= ROOM_DEPTH && Math.abs(a) <= 1) {
				for (int y = LEDGE_WALK_Y; y < LEDGE_WALK_Y + ROOM_HEIGHT; y++) col[y] = cell(AIR, 0);
				if (d == ROOM_MIDDLE && Math.abs(a) == 1) {
					col[LEDGE_WALK_Y + 2] = cell(LAMP, dirOf(-a * e.intoZ(), -a * e.intoX()));
				}
			} else if (doorAt(d, a)) {
				int facing = a == 0 ? into : dirOf(a * e.intoZ(), a * e.intoX());
				col[LEDGE_WALK_Y] = cell(STAFF_LOWER, facing);
				col[LEDGE_WALK_Y + 1] = cell(STAFF_UPPER, facing);
			} else if (behindDoor(d, a)) {
				col[LEDGE_WALK_Y] = cell(AIR, 0);
				col[LEDGE_WALK_Y + 1] = cell(AIR, 0);
			}
		}
	}

	// ---------------------------------------------------------------- navigation (ghost trains)

	/** Centre of node (i, j). */
	public int[] node(long i, long j) {
		return new int[]{colX(i), rowZ(j)};
	}

	public List<long[]> neighbours(long i, long j) {
		List<long[]> out = new ArrayList<>(4);
		if (open(H, i, j)) out.add(new long[]{i + 1, j});
		if (open(H, i - 1, j)) out.add(new long[]{i - 1, j});
		if (open(V, i, j)) out.add(new long[]{i, j + 1});
		if (open(V, i, j - 1)) out.add(new long[]{i, j - 1});
		return out;
	}
}
