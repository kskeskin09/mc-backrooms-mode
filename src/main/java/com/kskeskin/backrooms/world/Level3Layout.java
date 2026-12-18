package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure (Minecraft-independent) layout of Level 3, the civil defence shelter: endless, long tunnels.
 *
 * <h2>Tunnels</h2>
 * Tunnels run along a jittered grid: row j runs east-west at z = {@link #rowZ}(j), column i runs north-south at
 * x = {@link #colX}(i); rows and columns are about {@link #CELL} blocks apart (each one shifted by up to
 * {@link #JITTER}). Where a row meets a column is a <b>node</b>. The stretch of a row between two neighbouring nodes is
 * an H edge, the stretch of a column a V edge; an edge is a tunnel or solid rock. Every node has at least two tunnels,
 * so there are no dead ends: a node is a turn, a T (fork), a crossing (4 ways, now and then) or, rarely, just a
 * straight tunnel. So you meet a fork or a turn about every 92 blocks (68..116).
 * <p>
 * A tunnel is {@link #WIDTH} wide (interior) and 5 high (y = FLOOR_Y + 1 .. CEILING_Y - 1). On the ceiling, every 4
 * blocks a fluorescent fitting 3 tubes wide across the tunnel (1 lamp, 3 dark).
 *
 * <h2>Exits</h2>
 * Some tunnels (edges) have a steel exit door in one side wall at a random spot; none inside the 800x800 square around
 * the arrival point. Behind it: a straight bright corridor ({@link #ROOM_DEPTH} long) with a second door in its back wall.
 *
 * <h2>Regions</h2>
 * A region is one grid cell: node (i, j) with the tunnels east and south of it. A region may be home to one of the
 * Weeping (the entity), standing somewhere in one of those two tunnels.
 */
public final class Level3Layout {
	/**
	 * Kerem (2026-12-18): a fork or turn every 90-odd blocks. CELL and the jitter are whole lamp steps, so every tunnel
	 * between two nodes is a multiple of LAMP_STEP long and the fittings stay evenly spaced through the crossings.
	 */
	public static final int CELL = 92;
	/** Each row/column is shifted by -JITTER..+JITTER in steps of LAMP_STEP. */
	public static final int JITTER = 12;
	public static final int WIDTH = 5;
	/** Half the width: the interior is centre - HALF .. centre + HALF. */
	public static final int HALF = 2;
	public static final int FLOOR_Y = 1;
	public static final int CEILING_Y = 7;
	public static final int LAMP_STEP = 4;
	/** Chance that the tunnel between two neighbouring nodes is there. */
	public static final double OPEN = 0.65;
	/** Chance that a tunnel has an exit door (outside the exit-free square). */
	public static final double EXIT_CHANCE = 0.025;   // Kerem: 4% of the 150-block tunnels; scaled to 92 so doors stay as far apart
	/** No exit door within +-400 blocks of the arrival point (an 800x800 square). */
	public static final int EXIT_FREE_HALF = 400;
	/** Chance that a region is home to one of the Weeping (none in the 5x5 regions around the arrival). */
	public static final double WEEPER_CHANCE = 0.25;   // was 0.4 with 150-block cells: same Weeping per block of tunnel

	/**
	 * Exit corridor (Kerem: a straight corridor instead of stairs): door in the tunnel wall, 3 wide, ROOM_DEPTH long,
	 * 3 high inside, whole ceiling bright white light, second door at the far end.
	 */
	public static final int ROOM_DEPTH = 12;
	public static final int ROOM_HEIGHT = 3;

	private final long seed;

	public Level3Layout(long seed) {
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
		return mix(seed ^ 0x3B0B3L ^ mix(a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L));
	}

	/** 0..1 */
	private double chance(long a, long b, long salt) {
		return (hash(a, b, salt) >>> 11) * 0x1.0p-53;
	}

	// ---------------------------------------------------------------- grid

	public int rowZ(long j) {
		return (int) (j * CELL) + LAMP_STEP * ((int) Math.floorMod(hash(j, 0, 1), 2 * JITTER / LAMP_STEP + 1) - JITTER / LAMP_STEP);
	}

	public int colX(long i) {
		return (int) (i * CELL) + LAMP_STEP * ((int) Math.floorMod(hash(i, 0, 2), 2 * JITTER / LAMP_STEP + 1) - JITTER / LAMP_STEP);
	}

	/** Edge kinds. */
	public static final int H = 0, V = 1;

	private boolean rawOpen(int kind, long i, long j) {
		// the arrival tunnel (east of node 0,0) is always there
		if (kind == H && i == 0 && j == 0) return true;
		return chance(i, j, kind == H ? 11 : 12) < OPEN;
	}

	/** The four edges at node (i, j): east, west, south, north as {kind, i, j}. */
	private static long[][] edgesAt(long i, long j) {
		return new long[][]{{H, i, j}, {H, i - 1, j}, {V, i, j}, {V, i, j - 1}};
	}

	/** Edges a node with fewer than two tunnels opens on its own (so nothing is a dead end or cut off). */
	private boolean forcedBy(long ni, long nj, int kind, long i, long j) {
		long[][] es = edgesAt(ni, nj);
		int deg = 0;
		for (long[] e : es) if (rawOpen((int) e[0], e[1], e[2])) deg++;
		if (deg >= 2) return false;
		// closed edges in a fixed random order; the first (2 - deg) of them open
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

	/** Number of tunnels at node (i, j) (2..4). */
	public int degree(long i, long j) {
		int d = 0;
		for (long[] e : edgesAt(i, j)) if (open((int) e[0], e[1], e[2])) d++;
		return d;
	}

	/** Grid rows (or columns) whose centre line may be within {@code reach} of coordinate v. */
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

	/** Index of the column (row) interval containing x (z): colX(i) <= x < colX(i + 1). */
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

	/** Is (x, z) inside a tunnel (or a node where tunnels meet)? */
	public boolean isTunnel(int x, int z) {
		for (long j : near(z, true, HALF)) {
			// on row j: inside an open H edge (including the node squares at its ends)
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				int a = colX(k), b = colX(k + 1);
				if (x >= a - HALF && x <= b + HALF && open(H, k, j)) return true;
			}
		}
		for (long i : near(x, false, HALF)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				int a = rowZ(k), b = rowZ(k + 1);
				if (z >= a - HALF && z <= b + HALF && open(V, i, k)) return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- lamps

	/** 0 = no lamp, 1 = the middle tube of a fitting (gives the light), 2 = a side tube. */
	public int lamp(int x, int z) {
		int best = 0;
		for (long j : near(z, true, 1)) {
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				if (!open(H, k, j)) continue;
				int a = colX(k), b = colX(k + 1);
				if (x < a || x > b - 3 || (x - a) % LAMP_STEP != 0) continue;
				int d = Math.abs(z - rowZ(j));
				best = Math.max(best, d == 0 ? 2 : 1);
			}
		}
		for (long i : near(x, false, 1)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				if (!open(V, i, k)) continue;
				int a = rowZ(k), b = rowZ(k + 1);
				if (z < a || z > b - 3 || (z - a) % LAMP_STEP != 0) continue;
				int d = Math.abs(x - colX(i));
				best = Math.max(best, d == 0 ? 2 : 1);
			}
		}
		return best == 2 ? 1 : best == 1 ? 2 : 0;
	}

	/** Every lamp tube (x, z) within the square of +-r around (cx, cz). */
	public List<int[]> lampsNear(int cx, int cz, int r) {
		List<int[]> out = new ArrayList<>();
		long j0 = rowIndex(cz - r), j1 = rowIndex(cz + r) + 1;
		long i0 = colIndex(cx - r), i1 = colIndex(cx + r) + 1;
		for (long j = j0; j <= j1; j++) {
			int z = rowZ(j);
			if (Math.abs(z - cz) > r + 1) continue;
			for (long i = i0 - 1; i <= i1; i++) {
				if (!open(H, i, j)) continue;
				int a = colX(i), b = colX(i + 1);
				for (int x = a; x <= b - 3; x += LAMP_STEP) {
					if (Math.abs(x - cx) > r) continue;
					for (int dz = -1; dz <= 1; dz++) out.add(new int[]{x, z + dz});
				}
			}
		}
		for (long i = i0; i <= i1; i++) {
			int x = colX(i);
			if (Math.abs(x - cx) > r + 1) continue;
			for (long j = j0 - 1; j <= j1; j++) {
				if (!open(V, i, j)) continue;
				int a = rowZ(j), b = rowZ(j + 1);
				for (int z = a; z <= b - 3; z += LAMP_STEP) {
					if (Math.abs(z - cz) > r) continue;
					for (int dx = -1; dx <= 1; dx++) out.add(new int[]{x + dx, z});
				}
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- exits

	/**
	 * An exit: the door (lower half at x, FLOOR_Y + 1, z) in the side wall of a tunnel, {@code intoX/intoZ} = from the
	 * tunnel into the room. The room is 3 wide (across: x +- 1 or z +- 1) and ROOM_DEPTH deep; the second door is in
	 * its back wall, straight across from the first; behind it a one block deep alcove.
	 */
	public record Exit(int x, int z, int intoX, int intoZ) {
		public int[] bottomDoor() {
			return new int[]{x + (ROOM_DEPTH + 1) * intoX, FLOOR_Y + 1, z + (ROOM_DEPTH + 1) * intoZ};
		}

		/** Position (depth along into, offset across) of (px, pz) relative to the door, or null if far. */
		int[] local(int px, int pz) {
			int d = (px - x) * intoX + (pz - z) * intoZ;
			int a = (px - x) * intoZ + (pz - z) * intoX;
			return new int[]{d, a};
		}
	}

	/** The exit door of tunnel (kind, i, j), or null. */
	public Exit exit(int kind, long i, long j) {
		if (!open(kind, i, j) || chance(i, j, kind == H ? 21 : 22) >= EXIT_CHANCE) return null;
		Random rnd = new Random(hash(i, j, kind == H ? 23 : 24));
		int side = rnd.nextBoolean() ? 1 : -1;
		Exit e;
		if (kind == H) {
			int a = colX(i), b = colX(i + 1);
			int x = a + 12 + rnd.nextInt(Math.max(1, b - a - 24));
			e = new Exit(x, rowZ(j) + side * (HALF + 1), 0, side);
		} else {
			int a = rowZ(j), b = rowZ(j + 1);
			int z = a + 12 + rnd.nextInt(Math.max(1, b - a - 24));
			e = new Exit(colX(i) + side * (HALF + 1), z, side, 0);
		}
		if (Math.abs(e.x() - arrivalX()) < EXIT_FREE_HALF && Math.abs(e.z() - arrivalZ()) < EXIT_FREE_HALF) return null;
		return e;
	}

	/** Exits whose room might contain (x, z). */
	public List<Exit> exitsNear(int x, int z) {
		List<Exit> out = new ArrayList<>(2);
		int reach = HALF + ROOM_DEPTH + 4;
		for (long j : near(z, true, reach)) {
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				Exit e = exit(H, k, j);
				if (e != null && Math.abs(e.x() - x) <= 3) out.add(e);
			}
		}
		for (long i : near(x, false, reach)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				Exit e = exit(V, i, k);
				if (e != null && Math.abs(e.z() - z) <= 3) out.add(e);
			}
		}
		return out;
	}

	/** Parts of an exit, for the chunk generator. */
	public static final int R_NONE = 0, R_DOOR = 1, R_ROOM = 2, R_BOTTOM_DOOR = 3, R_ALCOVE = 4, R_SHELL = 5;

	/** What of an exit is at column (x, z): R_* and the exit (or null). */
	public Object[] roomPart(int x, int z) {
		for (Exit e : exitsNear(x, z)) {
			int[] l = e.local(x, z);
			int d = l[0], a = l[1];
			if (d == 0 && a == 0) return new Object[]{R_DOOR, e};
			if (d >= 1 && d <= ROOM_DEPTH && Math.abs(a) <= 1) return new Object[]{R_ROOM, e};
			if (d == ROOM_DEPTH + 1 && a == 0) return new Object[]{R_BOTTOM_DOOR, e};
			if (d == ROOM_DEPTH + 2 && a == 0) return new Object[]{R_ALCOVE, e};
			if (d >= 0 && d <= ROOM_DEPTH + 3 && Math.abs(a) <= 2) return new Object[]{R_SHELL, e};
		}
		return new Object[]{R_NONE, null};
	}

	/** The exit whose room (past the first door) contains (x, z), or null. */
	public Exit roomAt(int x, int z) {
		for (Exit e : exitsNear(x, z)) {
			int[] l = e.local(x, z);
			if (l[0] >= 1 && l[0] <= ROOM_DEPTH + 2 && Math.abs(l[1]) <= 1) return e;
		}
		return null;
	}

	/** The exit whose first door's lower half is at (x, z), or null. */
	public Exit exitWithDoor(int x, int z) {
		for (Exit e : exitsNear(x, z)) if (e.x() == x && e.z() == z) return e;
		return null;
	}

	/** The exit whose second (bottom) door's lower half is at (x, z), or null. */
	public Exit exitWithBottomDoor(int x, int z) {
		for (Exit e : exitsNear(x, z)) {
			int[] b = e.bottomDoor();
			if (b[0] == x && b[2] == z) return e;
		}
		return null;
	}

	/** The nearest exit to (x, z) found within the given number of cells (testing). */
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

	// ---------------------------------------------------------------- arrival

	public int arrivalX() {
		return colX(0) + 6;
	}

	public int arrivalZ() {
		return rowZ(0) + HALF;
	}

	/**
	 * Spot for the n-th arriving player: side by side along the south wall of the arrival tunnel, facing the north
	 * wall ("IT CAN'T MOVE IN THE LIGHT" is written there); more than 5: the next row in front.
	 */
	public int[] arrival(int n) {
		int along = n % WIDTH, row = n / WIDTH;
		return new int[]{arrivalX() + along, arrivalZ() - row};
	}

	public static final float ARRIVAL_YAW = 180.0F;

	/** The STAY TOGETHER barrel, just west of the arrival spots (to their left). */
	public int[] barrel() {
		return new int[]{arrivalX() - 2, rowZ(0)};
	}

	// ---------------------------------------------------------------- wall writing

	/** Red writing on the walls (Kerem's texts). The last one is only on the wall the arrivals wake up facing. */
	public static final String[] TEXTS = {
			"OUTSIDE IS SAFER THAN INSIDE",
			"IT KILLED EVERYBODY",
			"RUN AWAY",
			"IT'S COMING FOR YOU",
			"I'D RATHER DIE BY THE BOMBS",
			"IT KILLED MY FAMILY",
			"IT CAN'T MOVE IN THE LIGHT",
	};
	public static final int SPAWN_TEXT = TEXTS.length - 1;
	/** Writings per tunnel on average far from any exit (about every second tunnel)... */
	public static final double TEXT_CHANCE = 0.3;   // was 0.5 with 150-block tunnels: same writing per block of tunnel
	/** ... three times as many right at an exit door, fading back to normal this far (blocks) away from it. */
	public static final double TEXT_EXIT_BOOST = 3.0;
	public static final double TEXT_EXIT_REACH = 120.0;
	/** Places for writing along a tunnel (each one its own stretch of wall, so they never overlap). */
	private static final int TEXT_SLOTS = 6;
	/** The writing is on the upper (white) part of the wall, at this height. */
	public static final int TEXT_Y = FLOOR_Y + 3;

	/** Blocks (16 px tiles) a text needs: 3x5 letters, 4 px apart, a pixel of margin on each side. */
	public static int textTiles(int text) {
		return (TEXTS[text].length() * 4 - 1 + 4 + 15) / 16;
	}

	/** First global tile index of each text (the decal block's TILE property counts through all of them). */
	public static int tileStart(int text) {
		int n = 0;
		for (int i = 0; i < text; i++) n += textTiles(i);
		return n;
	}

	public static final int TOTAL_TILES = tileStart(TEXTS.length);
	/**
	 * Scare (never placed by the layout): what a writing turns into while you look at it, letter by letter
	 * (frames in {@link Level3WritingFrames}, after the placed tiles). Keep in sync with tools/make_level3_writing.py.
	 */
	public static final String[] HIDDEN_TEXTS = {"BEHIND YOU", "IT SEES YOU"};

	/** Which text a placed tile belongs to (-1 if it is not a placed tile). */
	public static int textOfTile(int tile) {
		for (int t = 0; t < TEXTS.length; t++) if (tile >= tileStart(t) && tile < tileStart(t) + textTiles(t)) return t;
		return -1;
	}

	/** Writings of a tunnel, worked out once (chunk generation asks for every wall block). */
	private final java.util.Map<Long, List<int[]>> writingCache = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * The writings on tunnel (kind, i, j): each {text, first block along the tunnel, side (+-1)}. Read from inside
	 * the tunnel they run left to right. The closer to an exit door, the more of them (TEXT_EXIT_BOOST).
	 */
	private List<int[]> writings(int kind, long i, long j) {
		long key = hash(i, j, kind == H ? 45 : 46);
		List<int[]> cached = writingCache.get(key);
		if (cached != null) return cached;
		List<int[]> out = computeWritings(kind, i, j);
		if (writingCache.size() > 4096) writingCache.clear();
		writingCache.put(key, out);
		return out;
	}

	private List<int[]> computeWritings(int kind, long i, long j) {
		if (!open(kind, i, j)) return List.of();
		if (kind == H && i == 0 && j == 0) return List.of(new int[]{SPAWN_TEXT, arrivalX() + 2 - textTiles(SPAWN_TEXT) / 2, -1});
		int a = kind == H ? colX(i) : rowZ(j), b = kind == H ? colX(i + 1) : rowZ(j + 1);
		int from = a + HALF + 6, to = b - HALF - 6;
		int slot = (to - from) / TEXT_SLOTS;
		int line = kind == H ? rowZ(j) : colX(i);
		Exit door = exit(kind, i, j);
		List<Exit> exits = exitsAround(i, j);
		Random rnd = new Random(hash(i, j, kind == H ? 43 : 44));
		List<int[]> out = new ArrayList<>(2);
		for (int n = 0; n < TEXT_SLOTS; n++) {
			int text = rnd.nextInt(SPAWN_TEXT);
			int tiles = textTiles(text);
			int side = rnd.nextBoolean() ? 1 : -1;
			double roll = rnd.nextDouble();
			int offset = rnd.nextInt(Math.max(1, slot - tiles));
			if (slot - tiles < 1) continue;
			int start = from + n * slot + offset;
			// more writing the closer this stretch of wall is to an exit door
			int mid = start + tiles / 2;
			double wx = kind == H ? mid : line, wz = kind == H ? line : mid;
			double d = Double.MAX_VALUE;
			for (Exit e : exits) d = Math.min(d, Math.hypot(e.x() - wx, e.z() - wz));
			double boost = 1.0 + (TEXT_EXIT_BOOST - 1.0) * Math.max(0.0, 1.0 - d / TEXT_EXIT_REACH);
			if (roll >= TEXT_CHANCE / TEXT_SLOTS * boost) continue;
			if (door != null) {
				int doorAlong = kind == H ? door.x() : door.z();
				int doorSide = kind == H ? door.intoZ() : door.intoX();
				// never over or right next to the exit door
				if (doorAlong >= start - 3 && doorAlong < start + tiles + 3) {
					if (doorSide == side) side = -side;
				}
			}
			out.add(new int[]{text, start, side});
		}
		return out;
	}

	/** Every exit door in the tunnels around node (i, j). */
	private List<Exit> exitsAround(long i, long j) {
		List<Exit> out = new ArrayList<>(2);
		for (long a = i - 1; a <= i + 1; a++) {
			for (long b = j - 1; b <= j + 1; b++) {
				Exit h = exit(H, a, b), v = exit(V, a, b);
				if (h != null) out.add(h);
				if (v != null) out.add(v);
			}
		}
		return out;
	}

	/**
	 * Writing on the wall block at (x, z) (TEXT_Y), as {tile, facing} with facing 0 = north, 1 = east, 2 = south,
	 * 3 = west (the side the writing faces, into the tunnel), or null.
	 */
	public int[] wallText(int x, int z) {
		for (long j : near(z, true, HALF + 1)) {
			int line = rowZ(j);
			int side = z - line == HALF + 1 ? 1 : z - line == -(HALF + 1) ? -1 : 0;
			if (side == 0) continue;
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				for (int[] w : writings(H, k, j)) {
					if (w[2] != side) continue;
					int tiles = textTiles(w[0]);
					if (x < w[1] || x >= w[1] + tiles) continue;
					// north wall (side -1), read facing north: left to right = +x; south wall: left to right = -x
					int t = side < 0 ? x - w[1] : w[1] + tiles - 1 - x;
					return new int[]{tileStart(w[0]) + t, side < 0 ? 2 : 0};
				}
			}
		}
		for (long i : near(x, false, HALF + 1)) {
			int line = colX(i);
			int side = x - line == HALF + 1 ? 1 : x - line == -(HALF + 1) ? -1 : 0;
			if (side == 0) continue;
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				for (int[] w : writings(V, i, k)) {
					if (w[2] != side) continue;
					int tiles = textTiles(w[0]);
					if (z < w[1] || z >= w[1] + tiles) continue;
					// west wall (side -1), read facing west: left to right = -z; east wall: left to right = +z
					int t = side < 0 ? w[1] + tiles - 1 - z : z - w[1];
					return new int[]{tileStart(w[0]) + t, side < 0 ? 1 : 3};
				}
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- regions and the Weeping

	/** Region (cell) of a position: the node north-west of it. */
	public long[] regionOf(int x, int z) {
		return new long[]{colIndex(x), rowIndex(z)};
	}

	/** Where region (i, j)'s Weeping first stands, or null if the region has none. */
	public int[] weeperHome(long i, long j) {
		// none in the 5x5 regions around the arrival (about as far as the old 3x3 of 150-block regions)
		if (Math.abs(i) <= 2 && Math.abs(j) <= 2) return null;
		if (chance(i, j, 31) >= WEEPER_CHANCE) return null;
		Random rnd = new Random(hash(i, j, 32));
		boolean h = open(H, i, j), v = open(V, i, j);
		if (!h && !v) return null;
		int kind = h && v ? (rnd.nextBoolean() ? H : V) : h ? H : V;
		int off = rnd.nextInt(3) - 1;
		if (kind == H) {
			int a = colX(i), b = colX(i + 1);
			return new int[]{a + 10 + rnd.nextInt(Math.max(1, b - a - 20)), rowZ(j) + off};
		}
		int a = rowZ(j), b = rowZ(j + 1);
		return new int[]{colX(i) + off, a + 10 + rnd.nextInt(Math.max(1, b - a - 20))};
	}

	/** Centre of node (i, j) (always inside a tunnel). */
	public int[] node(long i, long j) {
		return new int[]{colX(i), rowZ(j)};
	}

	/** Centre of the node nearest to (x, z). */
	public int[] nearestNode(int x, int z) {
		long i = colIndex(x), j = rowIndex(z);
		if (Math.abs(colX(i + 1) - x) < Math.abs(colX(i) - x)) i++;
		if (Math.abs(rowZ(j + 1) - z) < Math.abs(rowZ(j) - z)) j++;
		return node(i, j);
	}

	/** Is (x, z) on the centre line (+-HALF) of a row, a column, or both? Returns {onRow, onColumn}. */
	public boolean[] lines(int x, int z) {
		return new boolean[]{near(z, true, HALF).length > 0, near(x, false, HALF).length > 0};
	}

	/** The tunnel stretch that (x, z) is in, as the nodes at its two ends {i0, j0, i1, j1}, or null. */
	public long[] edgeAt(int x, int z) {
		for (long j : near(z, true, HALF)) {
			long i = colIndex(x);
			for (long k = i - 1; k <= i + 1; k++) {
				if (x >= colX(k) - HALF && x <= colX(k + 1) + HALF && open(H, k, j)) return new long[]{k, j, k + 1, j};
			}
		}
		for (long i : near(x, false, HALF)) {
			long j = rowIndex(z);
			for (long k = j - 1; k <= j + 1; k++) {
				if (z >= rowZ(k) - HALF && z <= rowZ(k + 1) + HALF && open(V, i, k)) return new long[]{i, k, i, k + 1};
			}
		}
		return null;
	}

	/** The nodes connected to node (i, j) by a tunnel. */
	public List<long[]> neighbours(long i, long j) {
		List<long[]> out = new ArrayList<>(4);
		if (open(H, i, j)) out.add(new long[]{i + 1, j});
		if (open(H, i - 1, j)) out.add(new long[]{i - 1, j});
		if (open(V, i, j)) out.add(new long[]{i, j + 1});
		if (open(V, i, j - 1)) out.add(new long[]{i, j - 1});
		return out;
	}
}
