package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure (Minecraft-independent) layout generator for Level 1, the abandoned parking garage.
 *
 * <h2>Shape</h2>
 * The floor is cut into <b>cells</b> of 21x21 blocks. Most cells are an <b>aisle</b>: a 7 wide two lane
 * road through the middle (dashed lane line in the centre), and on both sides a row of parking spots
 * (3 wide, 6 deep, white lines between them); a thick column stands on the road side of each row
 * between every 4 spots.
 * <pre>
 *  oz  0      wall (or open when merged with the aisle next door)
 *      1..6   parking row   (columns at ox 9..11, oz 5..6)
 *      7..13  road          (lane line and lights over oz 10, a light every 8 blocks)
 *      14..19 parking row   (columns at ox 9..11, oz 14..15)
 *      20     wall
 *  ox  lines at 0, 4, 8, 12, 16, 20; spots 1-3, 5-7, 13-15, 17-19
 * </pre>
 * Cells are joined into a road network per <b>region</b> of 8x8 cells (168x168 blocks):
 * <ol>
 *   <li>Each region has a main direction (east-west or north-south): almost every link along it is open,
 *       so aisles run long and straight; links across it are rare.</li>
 *   <li>A randomised Kruskal step then adds just enough cross links that every cell of the region is reachable.
 *       Cells where the road turns or branches become open junctions (road arms + four pillars).</li>
 *   <li>Each region opens at least two links through its west and north border, so the whole level is connected.</li>
 *   <li>Two parallel aisles next to each other are sometimes merged (the wall between them removed):
 *       park - road - park park - road - park, and sometimes three or more side by side.</li>
 *   <li>Every region has one solid concrete core cell (like a stair core) with a fire exit door in its wall,
 *       usually at the back of a parking spot; the stairwell down to the next level is hidden inside the core. No door is closer
 *       than DOOR_MIN_DISTANCE blocks to the arrival point.</li>
 * </ol>
 */
public final class Level1Layout {
	public static final int CELL = 21;
	public static final int CELLS = 8;
	public static final int REGION = CELL * CELLS; // 168 blocks
	/** Middle of the road (and of the cell); the road is 7 wide (7..13) so the lane line and the lights sit exactly in the middle. */
	public static final int MID = 10;

	public static final int FLOOR_Y = 1;
	public static final int CEILING_Y = 7;

	/** Lights hang above the middle of the road, one every LAMP_SPACING blocks (7 dark blocks in between). */
	public static final int LAMP_SPACING = 8;

	/** Arrival point: the middle of region (0, 0). No exit door is closer than this. */
	public static final int ARRIVAL_X = REGION / 2, ARRIVAL_Z = REGION / 2;
	public static final int DOOR_MIN_DISTANCE = 70;

	/** ROOM: part of the stairwell behind the fire door (see stairPart). */
	public enum Column { FLOOR, LINE, WALL, EXIT, ROOM }

	/** Spot centres along a parking row where a door may go (spots 5-7 and 13-15). */
	private static final int[] DOOR_SPOTS = {6, 14};

	/** CORE: a solid block of concrete (like a stair or lift core); the white room hides inside it. */
	public enum CellType { AISLE_X, AISLE_Z, JUNCTION, CORE }

	/** Generated data for one region. */
	public static final class Region {
		public final boolean alongX;
		/** v[cx][cz]: road link between cell (cx-1,cz) and (cx,cz); cx = 0 is the west border. */
		final boolean[][] v = new boolean[CELLS][CELLS];
		/** h[cx][cz]: road link between cell (cx,cz-1) and (cx,cz); cz = 0 is the north border. */
		final boolean[][] h = new boolean[CELLS][CELLS];
		/** Wish to merge two parallel aisles (only honoured when both really are aisles). Internal edges only. */
		final boolean[][] mv = new boolean[CELLS][CELLS];
		final boolean[][] mh = new boolean[CELLS][CELLS];
		/** Exit door (world coordinates) and the direction from the door into the white room; doorX = Integer.MIN_VALUE if none. */
		public int doorX = Integer.MIN_VALUE, doorZ, intoX, intoZ;
		/** The solid core cell behind the exit door (never on the region border), -1 if none. */
		int coreCx = -1, coreCz = -1;

		boolean isCore(int cx, int cz) {
			return cx == coreCx && cz == coreCz;
		}

		Region(boolean alongX) {
			this.alongX = alongX;
		}

		public boolean hasDoor() {
			return doorX != Integer.MIN_VALUE;
		}
	}

	private final long seed;
	private final ConcurrentHashMap<Long, Region> cache = new ConcurrentHashMap<>();

	public Level1Layout(long seed) {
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
		return mix(seed ^ 0x5EED1L ^ mix(a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt));
	}

	// ---------------------------------------------------------------- regions

	public Region region(int rx, int rz) {
		long key = ((long) rx << 32) ^ (rz & 0xffffffffL);
		Region r = cache.get(key);
		if (r == null) {
			if (cache.size() > 4096) cache.clear();
			r = generate(rx, rz);
			cache.put(key, r);
		}
		return r;
	}

	private boolean alongX(int rx, int rz) {
		long d = hash(Math.floorDiv(rx, 2), Math.floorDiv(rz, 2), 11);
		long own = hash(rx, rz, 12);
		boolean x = (d & 1) == 0;
		if (Math.floorMod(own, 100) < 25) x = !x;
		return x;
	}

	private Region generate(int rx, int rz) {
		Random rnd = new Random(hash(rx, rz, 1));
		Region r = new Region(alongX(rx, rz));
		double main = 0.97, cross = 0.01;

		for (int cx = 0; cx < CELLS; cx++) {
			for (int cz = 0; cz < CELLS; cz++) {
				r.v[cx][cz] = rnd.nextDouble() < (r.alongX ? main : cross);
				r.h[cx][cz] = rnd.nextDouble() < (r.alongX ? cross : main);
				r.mv[cx][cz] = cx > 0 && rnd.nextDouble() < 0.35;
				r.mh[cx][cz] = cz > 0 && rnd.nextDouble() < 0.35;
			}
		}
		// one or two cross roads that cut through the parallel aisles (the turns between them)
		int crossRoads = 1 + (rnd.nextDouble() < 0.2 ? 1 : 0);
		int first = rnd.nextInt(CELLS);
		for (int k = 0; k < crossRoads; k++) {
			int line = k == 0 ? first : Math.floorMod(first + 3 + rnd.nextInt(3), CELLS);
			// the cross road runs most of the way, sometimes stopping early
			int from = rnd.nextDouble() < 0.7 ? 1 : 1 + rnd.nextInt(3);
			int to = rnd.nextDouble() < 0.7 ? CELLS - 1 : CELLS - 1 - rnd.nextInt(3);
			for (int i = from; i <= to; i++) {
				if (r.alongX) r.h[line][i] = true;
				else r.v[i][line] = true;
			}
		}

		// The exit door's core: a solid cell that is taken out of the road network
		List<int[]> cores = new ArrayList<>();
		// (cells 1..CELLS-3, so the core and all its neighbours have links owned by this region)
		for (int cx = 1; cx <= CELLS - 3; cx++) {
			for (int cz = 1; cz <= CELLS - 3; cz++) {
				int mx = rx * REGION + cx * CELL + MID, mz = rz * REGION + cz * CELL + MID;
				if (Math.hypot(mx - ARRIVAL_X, mz - ARRIVAL_Z) >= DOOR_MIN_DISTANCE + CELL) cores.add(new int[]{cx, cz});
			}
		}
		if (!cores.isEmpty()) {
			int[] core = cores.get(rnd.nextInt(cores.size()));
			r.coreCx = core[0];
			r.coreCz = core[1];
			r.v[core[0]][core[1]] = r.v[core[0] + 1][core[1]] = false;
			r.h[core[0]][core[1]] = r.h[core[0]][core[1] + 1] = false;
		}

		// connect everything inside the region (Kruskal over the links that are still closed)
		int[] parent = new int[CELLS * CELLS];
		for (int i = 0; i < parent.length; i++) parent[i] = i;
		List<int[]> closed = new ArrayList<>();
		for (int cx = 0; cx < CELLS; cx++) {
			for (int cz = 0; cz < CELLS; cz++) {
				if (cx > 0 && !r.isCore(cx, cz) && !r.isCore(cx - 1, cz)) {
					if (r.v[cx][cz]) union(parent, cx * CELLS + cz, (cx - 1) * CELLS + cz);
					else closed.add(new int[]{0, cx, cz});
				}
				if (cz > 0 && !r.isCore(cx, cz) && !r.isCore(cx, cz - 1)) {
					if (r.h[cx][cz]) union(parent, cx * CELLS + cz, cx * CELLS + cz - 1);
					else closed.add(new int[]{1, cx, cz});
				}
			}
		}
		Collections.shuffle(closed, rnd);
		for (int[] e : closed) {
			int a = e[1] * CELLS + e[2];
			int b = e[0] == 0 ? (e[1] - 1) * CELLS + e[2] : e[1] * CELLS + e[2] - 1;
			if (find(parent, a) != find(parent, b)) {
				union(parent, a, b);
				if (e[0] == 0) r.v[e[1]][e[2]] = true;
				else r.h[e[1]][e[2]] = true;
			}
		}

		// borders: at least two links through the west and the north border
		ensureBorder(rnd, r.v, true);
		ensureBorder(rnd, r.h, false);

		placeDoor(rnd, r, rx, rz);
		return r;
	}

	private static void ensureBorder(Random rnd, boolean[][] arr, boolean west) {
		int open = 0;
		for (int i = 0; i < CELLS; i++) if (west ? arr[0][i] : arr[i][0]) open++;
		while (open < 2) {
			int i = rnd.nextInt(CELLS);
			if (west ? arr[0][i] : arr[i][0]) continue;
			if (west) arr[0][i] = true;
			else arr[i][0] = true;
			open++;
		}
	}

	/** Cell type from region-local data only (valid for cx, cz <= CELLS - 2, where all four links belong to this region). */
	private static CellType localType(Region r, int cx, int cz) {
		if (r.isCore(cx, cz)) return CellType.CORE;
		return type(r.v[cx][cz], r.v[cx + 1][cz], r.h[cx][cz], r.h[cx][cz + 1]);
	}

	private static CellType type(boolean w, boolean e, boolean n, boolean s) {
		boolean x = w || e, z = n || s;
		if (x && !z) return CellType.AISLE_X;
		if (z && !x) return CellType.AISLE_Z;
		return CellType.JUNCTION;
	}

	/**
	 * The fire exit is set in the wall of a cell next to the core, preferably at the back of a parking spot
	 * (an aisle running past the core). The white room lies inside the core, so from every other side the
	 * core is just a plain block of concrete.
	 */
	private void placeDoor(Random rnd, Region r, int rx, int rz) {
		if (r.coreCx < 0) return;
		List<int[]> best = new ArrayList<>(), other = new ArrayList<>();
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : dirs) {
			// the cell next to the core, and the direction from it into the core
			int nx = r.coreCx - d[0], nz = r.coreCz - d[1];
			CellType t = localType(r, nx, nz);
			boolean parkingBack = (t == CellType.AISLE_X && d[0] == 0) || (t == CellType.AISLE_Z && d[1] == 0);
			for (int spot : DOOR_SPOTS) {
				int wx = rx * REGION + nx * CELL, wz = rz * REGION + nz * CELL;
				int dx, dz;
				if (d[0] == 0) {
					dx = wx + spot;
					dz = d[1] > 0 ? wz + CELL - 1 : wz;
				} else {
					dz = wz + spot;
					dx = d[0] > 0 ? wx + CELL - 1 : wx;
				}
				if (Math.hypot(dx - ARRIVAL_X, dz - ARRIVAL_Z) < DOOR_MIN_DISTANCE) continue;
				(parkingBack ? best : other).add(new int[]{dx, dz, d[0], d[1]});
			}
		}
		List<int[]> options = best.isEmpty() ? other : best;
		if (options.isEmpty()) return;
		int[] o = options.get(rnd.nextInt(options.size()));
		r.doorX = o[0];
		r.doorZ = o[1];
		r.intoX = o[2];
		r.intoZ = o[3];
	}

	private static void union(int[] p, int a, int b) {
		p[find(p, a)] = find(p, b);
	}

	private static int find(int[] p, int i) {
		while (p[i] != i) {
			p[i] = p[p[i]];
			i = p[i];
		}
		return i;
	}

	// ---------------------------------------------------------------- cell queries (global cell coordinates)

	private Region regionOfCell(int gx, int gz) {
		return region(Math.floorDiv(gx, CELLS), Math.floorDiv(gz, CELLS));
	}

	/** Road link through the west side of cell (gx, gz). */
	public boolean linkW(int gx, int gz) {
		return regionOfCell(gx, gz).v[Math.floorMod(gx, CELLS)][Math.floorMod(gz, CELLS)];
	}

	public boolean linkN(int gx, int gz) {
		return regionOfCell(gx, gz).h[Math.floorMod(gx, CELLS)][Math.floorMod(gz, CELLS)];
	}

	public CellType cellType(int gx, int gz) {
		if (regionOfCell(gx, gz).isCore(Math.floorMod(gx, CELLS), Math.floorMod(gz, CELLS))) return CellType.CORE;
		return type(linkW(gx, gz), linkW(gx + 1, gz), linkN(gx, gz), linkN(gx, gz + 1));
	}

	/** Is the wall on the north side of aisle (gx, gz) removed, joining it with the aisle to the north? */
	public boolean mergedN(int gx, int gz) {
		if (!regionOfCell(gx, gz).mh[Math.floorMod(gx, CELLS)][Math.floorMod(gz, CELLS)]) return false;
		return cellType(gx, gz) == CellType.AISLE_X && cellType(gx, gz - 1) == CellType.AISLE_X;
	}

	public boolean mergedW(int gx, int gz) {
		if (!regionOfCell(gx, gz).mv[Math.floorMod(gx, CELLS)][Math.floorMod(gz, CELLS)]) return false;
		return cellType(gx, gz) == CellType.AISLE_Z && cellType(gx - 1, gz) == CellType.AISLE_Z;
	}

	// ---------------------------------------------------------------- block queries

	// ---------------------------------------------------------------- the stairwell behind the fire door

	public static final int ST_NONE = -1;
	public static final int ST_DOOR = 0;
	public static final int ST_LANDING = 1;
	public static final int ST_BOTTOM = 2;
	public static final int ST_BOTTOM_DOOR = 3;
	/** ST_STAIR + k for step k = 1..5. */
	public static final int ST_STAIR = 10;
	/** Floor (top block) of the lower area, 5 blocks below the garage floor. */
	public static final int BOTTOM_FLOOR_Y = FLOOR_Y - 5;

	/**
	 * The stairwell behind Level 1's fire door, hidden in the core. Seen from the door, looking in:
	 * <pre>
	 *  into 9..11  lower area, 4 wide, 5 blocks down; door in its left wall at into 10
	 *  into 4..8   on the right: 2 wide stairs, 5 steps down (left of them: wall)
	 *  into 1..3   landing, 4 wide (lat -1..2; the door is at lat 0)
	 *  into 0      the fire door
	 * </pre>
	 * Lateral {@code lat} counts to the right of someone walking in.
	 */
	public static int stairPart(int x, int z, int dx, int dz, int ix, int iz) {
		int rx = -iz, rz = ix; // right hand
		int into = (x - dx) * ix + (z - dz) * iz;
		int lat = (x - dx) * rx + (z - dz) * rz;
		if (into == 0) return lat == 0 ? ST_DOOR : ST_NONE;
		if (into >= 1 && into <= 3 && lat >= -1 && lat <= 2) return ST_LANDING;
		if (into >= 4 && into <= 8 && lat >= 1 && lat <= 2) return ST_STAIR + (into - 3);
		if (into >= 9 && into <= 11 && lat >= -1 && lat <= 2) return ST_BOTTOM;
		if (into == 10 && lat == -2) return ST_BOTTOM_DOOR;
		return ST_NONE;
	}

	/** Part of the stairwell at (x, z), or ST_NONE. */
	public int stairPart(int x, int z) {
		Region r = region(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION));
		if (!r.hasDoor()) return ST_NONE;
		return stairPart(x, z, r.doorX, r.doorZ, r.intoX, r.intoZ);
	}

	/** Is (x, z) inside a solid core cell? */
	public boolean inCore(int x, int z) {
		return cellType(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)) == CellType.CORE;
	}

	/** Is there a (always on) light in the stairwell ceiling above (x, z)? */
	public boolean stairLamp(int x, int z) {
		Region r = region(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION));
		if (!r.hasDoor()) return false;
		int rx = -r.intoZ, rz = r.intoX;
		int into = (x - r.doorX) * r.intoX + (z - r.doorZ) * r.intoZ;
		int lat = (x - r.doorX) * rx + (z - r.doorZ) * rz;
		return (into == 2 && (lat == 0 || lat == 1)) || (into == 6 && (lat == 1 || lat == 2)) || (into == 10 && (lat == 0 || lat == 1));
	}

	/** The door in the lower area of region r's stairwell (its lower block, at the lower area's floor + 1). */
	public static int[] bottomDoor(Region r) {
		int rx = -r.intoZ, rz = r.intoX;
		return new int[]{r.doorX + 10 * r.intoX - 2 * rx, BOTTOM_FLOOR_Y + 1, r.doorZ + 10 * r.intoZ - 2 * rz};
	}

	public Column column(int x, int z) {
		int part = stairPart(x, z);
		if (part == ST_DOOR) return Column.EXIT;
		if (part != ST_NONE) return Column.ROOM;
		int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
		int ox = x - gx * CELL, oz = z - gz * CELL;
		CellType t = cellType(gx, gz);
		if (t == CellType.CORE) return Column.WALL;
		boolean w = linkW(gx, gz), e = linkW(gx + 1, gz), n = linkN(gx, gz), s = linkN(gx, gz + 1);
		if (t == CellType.JUNCTION) {
			boolean ex = ox == 0 || ox == CELL - 1, ez = oz == 0 || oz == CELL - 1;
			if (ex && ez) return Column.WALL;
			if ((ox == 0 && !w) || (ox == CELL - 1 && !e) || (oz == 0 && !n) || (oz == CELL - 1 && !s)) return Column.WALL;
			if (isPillar(ox) && isPillar(oz)) return Column.WALL;
			boolean centre = ox >= 7 && ox <= 13 && oz >= 7 && oz <= 13;
			if (!centre && oz == MID && ((w && ox < 7) || (e && ox > 13)) && laneDash(x)) return Column.LINE;
			if (!centre && ox == MID && ((n && oz < 7) || (s && oz > 13)) && laneDash(z)) return Column.LINE;
			return Column.FLOOR;
		}
		// aisle: rotate into "road along x" coordinates
		boolean ax = t == CellType.AISLE_X;
		int a = ax ? ox : oz; // along the road
		int c = ax ? oz : ox; // across the road
		boolean openStart = ax ? w : n, openEnd = ax ? e : s;
		if ((a == 0 && !openStart) || (a == CELL - 1 && !openEnd)) return Column.WALL; // dead end
		boolean mergeStart = ax ? mergedN(gx, gz) : mergedW(gx, gz);
		boolean mergeEnd = ax ? mergedN(gx, gz + 1) : mergedW(gx + 1, gz);
		if ((c == 0 && !mergeStart) || (c == CELL - 1 && !mergeEnd)) return Column.WALL;
		if (c >= 7 && c <= 13) return c == MID && laneDash(ax ? x : z) ? Column.LINE : Column.FLOOR; // road
		if (a >= 9 && a <= 11 && isPillar(c)) return Column.WALL; // column on the road side of the parking row
		if (a % 4 == 0) return Column.LINE; // 0, 4, 8, 12, 16, 20
		return Column.FLOOR;
	}

	/** Dashed lane line in the middle of the road: 3 blocks painted, 3 blocks gap. */
	private static boolean laneDash(int along) {
		return Math.floorMod(along, 6) < 3;
	}

	private static boolean isPillar(int o) {
		return o == 5 || o == 6 || o == 14 || o == 15;
	}

	/** Is there a (motion sensor) ceiling light above (x, z)? Lights hang over the middle of every road. */
	public boolean lamp(int x, int z) {
		int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
		int ox = x - gx * CELL, oz = z - gz * CELL;
		boolean w = linkW(gx, gz), e = linkW(gx + 1, gz), n = linkN(gx, gz), s = linkN(gx, gz + 1);
		boolean xLamp = oz == MID && Math.floorMod(x, LAMP_SPACING) == 4;
		boolean zLamp = ox == MID && Math.floorMod(z, LAMP_SPACING) == 4;
		CellType t = cellType(gx, gz);
		if (t == CellType.CORE) return false;
		if (t == CellType.AISLE_X) return xLamp;
		if (t == CellType.AISLE_Z) return zLamp;
		boolean inX = (w && ox <= 13) || (e && ox >= 7);
		boolean inZ = (n && oz <= 13) || (s && oz >= 7);
		return (xLamp && inX) || (zLamp && inZ);
	}

	// ---------------------------------------------------------------- arrival

	/** A standing spot (block x, z) and the way to face. */
	public record Spot(int x, int z, float yaw) {
	}

	/**
	 * Arrival spots for {@code count} players: side by side along the back wall of a parking row near the
	 * middle of region (0, 0), facing away from the wall, one player per block. When the row is full
	 * the next row starts one block further out.
	 */
	public List<Spot> arrival(int count) {
		List<int[]> cells = new ArrayList<>();
		for (int cx = 0; cx < CELLS; cx++) for (int cz = 0; cz < CELLS; cz++) cells.add(new int[]{cx, cz});
		cells.sort((p, q) -> Integer.compare(distSq(p), distSq(q)));
		for (int[] cell : cells) {
			int gx = cell[0], gz = cell[1];
			CellType t = cellType(gx, gz);
			if (t == CellType.JUNCTION) continue;
			boolean ax = t == CellType.AISLE_X;
			// a wall behind us: the start side (north / west) if it is not merged
			for (int side = 0; side < 2; side++) {
				boolean merged = side == 0 ? (ax ? mergedN(gx, gz) : mergedW(gx, gz)) : (ax ? mergedN(gx, gz + 1) : mergedW(gx + 1, gz));
				if (merged) continue;
				List<Spot> spots = new ArrayList<>();
				for (int row = 1; row <= 5 && spots.size() < count; row++) {
					int c = side == 0 ? row : CELL - 1 - row;
					for (int k = 0; k < CELL; k++) {
						if (spots.size() >= count) break;
						// from the middle of the wall outwards: 10, 11, 9, 12, 8, ...
						int a = MID + (k % 2 == 0 ? k / 2 : -(k / 2 + 1));
						if (a < 1 || a > CELL - 2) continue;
						int x = gx * CELL + (ax ? a : c), z = gz * CELL + (ax ? c : a);
						Column col = column(x, z);
						if (col != Column.FLOOR && col != Column.LINE) continue;
						float yaw = ax ? (side == 0 ? 0F : 180F) : (side == 0 ? -90F : 90F);
						spots.add(new Spot(x, z, yaw));
					}
				}
				if (spots.size() >= count) return spots;
			}
		}
		// should never happen: fall back to the middle of the region
		List<Spot> spots = new ArrayList<>();
		for (int i = 0; i < count; i++) spots.add(new Spot(ARRIVAL_X + i, ARRIVAL_Z, 0F));
		return spots;
	}

	private static int distSq(int[] cell) {
		int dx = cell[0] * CELL + CELL / 2 - ARRIVAL_X, dz = cell[1] * CELL + CELL / 2 - ARRIVAL_Z;
		return dx * dx + dz * dz;
	}
}
