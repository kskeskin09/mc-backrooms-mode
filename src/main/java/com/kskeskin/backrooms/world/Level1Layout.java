package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure (Minecraft-independent) layout generator for Level 1, the abandoned parking garage.
 *
 * <h2>Rows</h2>
 * The garage is made of parallel east-west <b>rows</b>, 21 blocks deep (z):
 * <pre>
 *  c  0      wall (open when merged back to back with the row next door)
 *     1..6   parking (columns at c 5..6)
 *     7..13  road, 7 wide: dashed lane line and the lights over c = 10
 *     14..19 parking (columns at c 14..15)
 *     20     wall
 * </pre>
 * <h2>Along a row</h2>
 * A row is cut by <b>junction squares</b> (21x21) into <b>segments</b> of 2..6 parking blocks. A parking block is
 * 16 long: a 1 wide column (on the road side of both parking rows, a line behind it), then 4 spots of 3 with
 * lines between them; the segment ends with one more column, so between two columns it is always
 * 1+3+1+3+1+3+1+3+1. Columns never skip.
 * <p>
 * Junction squares line up in north-south streets. In a square the road can go on north and/or south (always at
 * least one of them), and east/west; so a square is a crossing, a T or a corner. Now and then a segment end is
 * walled off (dead end or corner). Rows next to each other are sometimes merged back to back.
 * <h2>Superblocks and regions</h2>
 * Along x the pattern repeats every {@link #SUPER} blocks: square, segment of n1 blocks, square, segment of n2
 * blocks, with n1 + n2 = 8 (so on average one junction or corner every 4 parking blocks, never fewer than 2).
 * A <b>region</b> is one superblock x 8 rows. Each region has one solid concrete <b>core</b> (a whole segment);
 * in the parking back wall of the row next to it is the fire exit door, and the stairwell hides inside the core.
 * Only every second region (on average) has one; no door lies within the 336x336 square around the arrival point.
 */
public final class Level1Layout {
	public static final int ROW = 21;
	public static final int SQUARE = 21;
	public static final int BLOCK = 16;
	public static final int BLOCKS_PER_SUPER = 8;
	/** Square + segment + square + segment; each segment is BLOCK * n + 1 long (the closing column). */
	public static final int SUPER = 2 * SQUARE + BLOCK * BLOCKS_PER_SUPER + 2;
	public static final int ROWS_PER_REGION = 8;

	public static final int FLOOR_Y = 1;
	public static final int CEILING_Y = 7;
	/** Middle of the road (and of a square). */
	public static final int MID = 10;

	/** Arrival point (middle of region 0, 0). */
	public static final int ARRIVAL_X = SUPER / 2, ARRIVAL_Z = ROW * ROWS_PER_REGION / 2;
	/** Share of regions that have an exit (one door per two regions). */
	public static final double DOOR_CHANCE = 0.5;

	/** ROOM: part of the stairwell behind the fire door (see stairPart). */
	public enum Column { FLOOR, LINE, WALL, EXIT, ROOM, ARRIVAL_DOOR, ARRIVAL_ROOM, ARRIVAL_SHELL }

	/** One region: the core and its door. */
	public static final class Region {
		/** Core: segment index (global) and row, or coreSeg = Long.MIN_VALUE if none. */
		long coreSeg = Long.MIN_VALUE;
		int coreRow;
		/** Exit door (world coordinates) and the direction from the door into the stairwell; doorX = Integer.MIN_VALUE if none. */
		public int doorX = Integer.MIN_VALUE, doorZ, intoX, intoZ;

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

	/** 0..1 */
	private double chance(long a, long b, long salt) {
		return (hash(a, b, salt) >>> 11) * 0x1.0p-53;
	}

	// ---------------------------------------------------------------- along x: squares and segments

	/** Parking blocks of the first segment of superblock sb (the second has 8 - n). */
	private int firstBlocks(long sb) {
		return 2 + (int) Math.floorMod(hash(sb, 0, 21), 5);
	}

	/** Blocks of segment k (global index: segment 2*sb is the first of superblock sb). */
	public int segmentBlocks(long k) {
		int n1 = firstBlocks(Math.floorDiv(k, 2));
		return Math.floorMod(k, 2) == 0 ? n1 : BLOCKS_PER_SUPER - n1;
	}

	public int segmentLength(long k) {
		return BLOCK * segmentBlocks(k) + 1;
	}

	/** Start x of square j (global index; square j is followed by segment j). */
	public int squareX(long j) {
		long sb = Math.floorDiv(j, 2);
		int x = (int) (sb * SUPER);
		if (Math.floorMod(j, 2) == 1) x += SQUARE + BLOCK * firstBlocks(sb) + 1;
		return x;
	}

	public int segmentX(long k) {
		return squareX(k) + SQUARE;
	}

	/** Where along x: {kind, index, offset}: kind 0 = square j, 1 = segment k; offset from its west end. */
	private long[] along(int x) {
		long sb = Math.floorDiv(x, SUPER);
		int u = x - (int) (sb * SUPER);
		int l1 = BLOCK * firstBlocks(sb) + 1;
		if (u < SQUARE) return new long[]{0, 2 * sb, u};
		u -= SQUARE;
		if (u < l1) return new long[]{1, 2 * sb, u};
		u -= l1;
		if (u < SQUARE) return new long[]{0, 2 * sb + 1, u};
		u -= SQUARE;
		return new long[]{1, 2 * sb + 1, u};
	}

	// ---------------------------------------------------------------- regions (cores and doors)

	public Region region(long sb, int rg) {
		long key = (sb << 32) ^ (rg & 0xffffffffL);
		Region r = cache.get(key);
		if (r == null) {
			if (cache.size() > 4096) cache.clear();
			r = generate(sb, rg);
			cache.put(key, r);
		}
		return r;
	}

	public Region regionAt(int x, int z) {
		return region(Math.floorDiv(x, SUPER), Math.floorDiv(Math.floorDiv(z, ROW), ROWS_PER_REGION));
	}

	private Region generate(long sb, int rg) {
		Region r = new Region();
		Random rnd = new Random(hash(sb, rg, 1));
		if (sb == 0 && rg == 0) {
			// the arrival region: its core hides the white room everyone wakes up in (no exit here)
			int[] a = arrivalDoor();
			r.coreSeg = a[4];
			r.coreRow = a[5];
			return r;
		}
		if (chance(sb, rg, 61) >= DOOR_CHANCE) return r;
		// no exit in the 3x3 regions around the arrival region (Kerem)
		if (Math.abs(sb) <= 1 && Math.abs(rg) <= 1) return r;
		List<int[]> options = new ArrayList<>();
		for (int s = 0; s < 2; s++) {
			long k = 2 * sb + s;
			int n = segmentBlocks(k);
			// core rows 1..6 of the region, so the door row (next to it) is in the region too
			for (int lr = 1; lr <= ROWS_PER_REGION - 2; lr++) {
				int row = rg * ROWS_PER_REGION + lr;
				for (int side = -1; side <= 1; side += 2) {
					int doorRow = row + side;
					for (int b = 0; b < n; b++) {
						for (int spot : new int[]{6, 10}) {
							int dx = segmentX(k) + BLOCK * b + spot;
							// door in the parking back wall of the door row, facing the core
							int dz = side < 0 ? doorRow * ROW + ROW - 1 : doorRow * ROW;
							options.add(new int[]{s, row, dx, dz, -side});
						}
					}
				}
			}
		}
		if (options.isEmpty()) return r;
		int[] o = options.get(rnd.nextInt(options.size()));
		r.coreSeg = 2 * sb + o[0];
		r.coreRow = o[1];
		r.doorX = o[2];
		r.doorZ = o[3];
		r.intoX = 0;
		r.intoZ = o[4];
		return r;
	}

	/** Is segment k of row r the solid core of its region? */
	public boolean isCore(long k, int row) {
		Region r = region(Math.floorDiv(k, 2), Math.floorDiv(row, ROWS_PER_REGION));
		return r.coreSeg == k && r.coreRow == row;
	}

	// ---------------------------------------------------------------- links

	private boolean rawVertical(long j, int row) {
		return chance(j, row, 31) < 0.55;
	}

	/** Road link between square (j, row - 1) and square (j, row). Every square has at least one of north/south. */
	public boolean linkN(long j, int row) {
		return rawVertical(j, row) || !rawVertical(j, row - 1);
	}

	/** Raw dead end: 0 none, 1 = segment closed at its west end, 2 = at its east end. */
	private int rawClosed(long k, int row) {
		double c = chance(k, row, 41);
		if (c < 0.06) return 1;
		if (c < 0.12) return 2;
		return 0;
	}

	/** Is the west side of square j open (towards segment j - 1)? */
	public boolean squareW(long j, int row) {
		if (isCore(j - 1, row)) return false;
		if (rawClosed(j - 1, row) != 2) return true;
		// never both sides of a square closed by dead ends: then the west one stays open
		return !(isCore(j, row) || rawClosed(j, row) == 1);
	}

	public boolean squareE(long j, int row) {
		if (isCore(j, row)) return false;
		return rawClosed(j, row) != 1;
	}

	/** Back to back with the row to the north (the wall between them is gone). */
	public boolean mergedN(long k, int row) {
		if (isCore(k, row) || isCore(k, row - 1)) return false;
		return chance(k, row, 51) < 0.3;
	}

	// ---------------------------------------------------------------- the stairwell behind the fire door

	public static final int ST_NONE = -1;
	public static final int ST_DOOR = 0;
	public static final int ST_LANDING = 1;
	public static final int ST_BOTTOM = 2;
	public static final int ST_BOTTOM_DOOR = 3;
	/** ST_STAIR + k for step k = 1..5. */
	public static final int ST_STAIR = 10;
	/** Floor (top block) of the upper area, 5 blocks above the garage floor. */
	public static final int UPPER_FLOOR_Y = FLOOR_Y + 5;
	/** Ceiling of the stairs and the upper area (5 high inside, like the garage). */
	public static final int UPPER_CEILING_Y = UPPER_FLOOR_Y + 6;
	/** Top of the solid core around the stairwell. */
	public static final int CORE_TOP_Y = UPPER_CEILING_Y + 1;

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

	/** Part of the stairwell at (x, z), or ST_NONE (door and stairwell always lie in the same region). */
	public int stairPart(int x, int z) {
		Region r = regionAt(x, z);
		if (!r.hasDoor()) return ST_NONE;
		return stairPart(x, z, r.doorX, r.doorZ, r.intoX, r.intoZ);
	}

	/** Is there a (always on) light in the stairwell ceiling above (x, z)? */
	public boolean stairLamp(int x, int z) {
		Region r = regionAt(x, z);
		if (!r.hasDoor()) return false;
		int rx = -r.intoZ, rz = r.intoX;
		int into = (x - r.doorX) * r.intoX + (z - r.doorZ) * r.intoZ;
		int lat = (x - r.doorX) * rx + (z - r.doorZ) * rz;
		return (into == 2 && (lat == 0 || lat == 1)) || (into == 6 && (lat == 1 || lat == 2)) || (into == 10 && (lat == 0 || lat == 1));
	}

	/** The door in the upper area of region r's stairwell (its lower block, at the upper area's floor + 1). */
	public static int[] bottomDoor(Region r) {
		int rx = -r.intoZ, rz = r.intoX;
		return new int[]{r.doorX + 10 * r.intoX - 2 * rx, UPPER_FLOOR_Y + 1, r.doorZ + 10 * r.intoZ - 2 * rz};
	}

	/** Is (x, z) inside a solid core? */
	public boolean inCore(int x, int z) {
		long[] a = along(x);
		return a[0] == 1 && isCore(a[1], Math.floorDiv(z, ROW));
	}

	// ---------------------------------------------------------------- block queries

	public Column column(int x, int z) {
		int ap = arrivalPart(x, z);
		if (ap == WhiteRoom.DOOR) return Column.ARRIVAL_DOOR;
		if (ap == WhiteRoom.INTERIOR) return Column.ARRIVAL_ROOM;
		if (WhiteRoom.isShell(ap)) return Column.ARRIVAL_SHELL;
		int sp = stairPart(x, z);
		if (sp == ST_DOOR) return Column.EXIT;
		if (sp != ST_NONE) return Column.ROOM;
		int row = Math.floorDiv(z, ROW), c = z - row * ROW;
		long[] a = along(x);
		int o = (int) a[2];
		if (a[0] == 0) return squareColumn(a[1], row, o, c);
		long k = a[1];
		if (isCore(k, row)) return Column.WALL;
		int len = segmentLength(k);
		if ((o == 0 && !squareE(k, row)) || (o == len - 1 && !squareW(k + 1, row))) return Column.WALL; // dead end
		if ((c == 0 && !mergedN(k, row)) || (c == ROW - 1 && !mergedN(k, row + 1))) return Column.WALL;
		if (c >= 7 && c <= 13) return c == MID && laneDash(o) ? Column.LINE : Column.FLOOR;
		int b = o % BLOCK;
		if (b == 0) return (c == 5 || c == 6 || c == 14 || c == 15) ? Column.WALL : Column.LINE; // column, line behind it
		if (b % 4 == 0) return Column.LINE;
		return Column.FLOOR;
	}

	private Column squareColumn(long j, int row, int ox, int oz) {
		boolean w = squareW(j, row), e = squareE(j, row), n = linkN(j, row), s = linkN(j, row + 1);
		boolean ex = ox == 0 || ox == SQUARE - 1, ez = oz == 0 || oz == SQUARE - 1;
		if (ex && ez) return Column.WALL;
		if ((ox == 0 && !w) || (ox == SQUARE - 1 && !e) || (oz == 0 && !n) || (oz == SQUARE - 1 && !s)) return Column.WALL;
		if (isPillar(ox) && isPillar(oz)) return Column.WALL;
		boolean centre = ox >= 7 && ox <= 13 && oz >= 7 && oz <= 13;
		if (!centre && oz == MID && ((w && ox < 7) || (e && ox > 13)) && laneDash(ox)) return Column.LINE;
		if (!centre && ox == MID && ((n && oz < 7) || (s && oz > 13)) && laneDash(oz)) return Column.LINE;
		return Column.FLOOR;
	}

	/** Dashed lane line in the middle of the road: 3 blocks painted, 3 blocks gap. */
	private static boolean laneDash(int along) {
		return Math.floorMod(along, 6) < 3;
	}

	private static boolean isPillar(int o) {
		return o == 5 || o == 6 || o == 14 || o == 15;
	}

	/**
	 * Is there a (motion sensor) ceiling light above (x, z)? Over the middle of every road, about every 8 blocks:
	 * in segments at 4 and 12 of every parking block; in a square right in its centre (also at corners) and near
	 * each open side.
	 */
	public boolean lamp(int x, int z) {
		int row = Math.floorDiv(z, ROW), c = z - row * ROW;
		long[] a = along(x);
		int o = (int) a[2];
		if (a[0] == 1) {
			if (isCore(a[1], row)) return false;
			return c == MID && (o % BLOCK == 4 || o % BLOCK == 12);
		}
		long j = a[1];
		if (o == MID && c == MID) return true;
		if (c == MID && o == 2) return squareW(j, row);
		if (c == MID && o == SQUARE - 3) return squareE(j, row);
		if (o == MID && c == 2) return linkN(j, row);
		if (o == MID && c == SQUARE - 3) return linkN(j, row + 1);
		return false;
	}

	/**
	 * Hidden light sources that come on with the light at (x, z) so the road edges and parking spots get light
	 * too (one tube 5 blocks up does not reach that far in Minecraft): 5 blocks to each side across the road,
	 * and for the light in a square's centre to all four sides. Only where there is floor.
	 */
	public List<int[]> lampHelpers(int x, int z) {
		List<int[]> out = new ArrayList<>();
		int row = Math.floorDiv(z, ROW), c = z - row * ROW;
		long[] a = along(x);
		boolean centre = a[0] == 0 && a[2] == MID && c == MID;
		boolean eastWest = c == MID;
		if (eastWest || centre) {
			addHelper(out, x, z - 5);
			addHelper(out, x, z + 5);
			// Kerem 2026-12-17: the parking spots by the walls were too dark
			addHelper(out, x, z - 8);
			addHelper(out, x, z + 8);
		}
		if (!eastWest || centre) {
			addHelper(out, x - 5, z);
			addHelper(out, x + 5, z);
			addHelper(out, x - 8, z);
			addHelper(out, x + 8, z);
		}
		return out;
	}

	private void addHelper(List<int[]> out, int x, int z) {
		Column col = column(x, z);
		if (col == Column.FLOOR || col == Column.LINE) out.add(new int[]{x, z});
	}

	// ---------------------------------------------------------------- the white arrival room (Kerem 2026-12-18)

	private volatile int[] arrivalDoor;

	/**
	 * The dark oak door of the white room players wake up in when they come from Level 0: in the parking back wall
	 * of a row next to region (0, 0)'s core, as close to the middle of the region as possible; the 3x3 white room
	 * ({@link WhiteRoom}) lies inside the core. {doorX, doorZ, intoX, intoZ, coreSegment, coreRow}.
	 */
	public int[] arrivalDoor() {
		int[] a = arrivalDoor;
		if (a != null) return a;
		long best = Long.MAX_VALUE;
		for (int s = 0; s < 2; s++) {
			int n = segmentBlocks(s);
			for (int row = 1; row <= ROWS_PER_REGION - 2; row++) {
				for (int side = -1; side <= 1; side += 2) {
					int doorRow = row + side;
					for (int b = 0; b < n; b++) {
						for (int spot : new int[]{6, 10}) {
							int dx = segmentX(s) + BLOCK * b + spot;
							int dz = side < 0 ? doorRow * ROW + ROW - 1 : doorRow * ROW;
							long d = (long) (dx - ARRIVAL_X) * (dx - ARRIVAL_X) + (long) (dz - ARRIVAL_Z) * (dz - ARRIVAL_Z);
							if (d < best) {
								best = d;
								a = new int[]{dx, dz, 0, -side, s, row};
							}
						}
					}
				}
			}
		}
		arrivalDoor = a;
		return a;
	}

	/** Part of the arrival room at (x, z) ({@link WhiteRoom} constants), or WhiteRoom.NONE. */
	public int arrivalPart(int x, int z) {
		int[] a = arrivalDoor();
		if (Math.abs(x - a[0]) > 4 || Math.abs(z - a[1]) > 4) return WhiteRoom.NONE;
		return WhiteRoom.classify(x, z, a[0], a[1], a[2], a[3]);
	}

	/** Yaw for looking along (fx, fz). */
	private static float yaw(int fx, int fz) {
		return (float) Math.toDegrees(Math.atan2(-fx, fz));
	}

	/** Spots inside the white room, facing the door: along the back wall first, then the rows in front of it. */
	public List<Spot> arrivalRoomSpots(int count) {
		int[] a = arrivalDoor();
		int ix = a[2], iz = a[3], rx = -iz, rz = ix;
		List<Spot> all = new ArrayList<>();
		for (int into = 3; into >= 1; into--) {
			for (int lat : new int[]{0, -1, 1}) all.add(new Spot(a[0] + into * ix + lat * rx, a[1] + into * iz + lat * rz, yaw(-ix, -iz)));
		}
		List<Spot> spots = new ArrayList<>();
		for (int i = 0; i < count; i++) spots.add(all.get(i % all.size()));
		return spots;
	}

	/** Spots in the garage right in front of the arrival room's door, looking away from it (once it is locked). */
	public List<Spot> arrivalOutsideSpots(int count) {
		int[] a = arrivalDoor();
		int ix = a[2], iz = a[3], rx = -iz, rz = ix;
		List<Spot> all = new ArrayList<>();
		for (int out = 2; out <= 3; out++) {
			for (int lat : new int[]{0, -1, 1}) all.add(new Spot(a[0] - out * ix + lat * rx, a[1] - out * iz + lat * rz, yaw(-ix, -iz)));
		}
		List<Spot> spots = new ArrayList<>();
		for (int i = 0; i < count; i++) spots.add(all.get(i % all.size()));
		return spots;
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
		List<long[]> options = new ArrayList<>();
		for (int row = 1; row < ROWS_PER_REGION - 1; row++) {
			for (long k = 0; k < 2; k++) {
				for (int side = 0; side < 2; side++) {
					long mx = segmentX(k) + segmentLength(k) / 2, mz = row * ROW + MID;
					long d = (mx - ARRIVAL_X) * (mx - ARRIVAL_X) + (mz - ARRIVAL_Z) * (mz - ARRIVAL_Z);
					options.add(new long[]{d, k, row, side});
				}
			}
		}
		options.sort((p, q) -> Long.compare(p[0], q[0]));
		for (long[] opt : options) {
			long k = opt[1];
			int row = (int) opt[2], side = (int) opt[3];
			if (isCore(k, row)) continue;
			// the wall behind us must be a wall (not merged)
			if (side == 0 ? mergedN(k, row) : mergedN(k, row + 1)) continue;
			int len = segmentLength(k), x0 = segmentX(k);
			List<Spot> spots = new ArrayList<>();
			for (int r = 1; r <= 5 && spots.size() < count; r++) {
				int z = row * ROW + (side == 0 ? r : ROW - 1 - r);
				for (int i = 0; i < len && spots.size() < count; i++) {
					// from the middle of the wall outwards
					int o = len / 2 + (i % 2 == 0 ? i / 2 : -(i / 2 + 1));
					if (o < 1 || o > len - 2) continue;
					Column col = column(x0 + o, z);
					if (col != Column.FLOOR && col != Column.LINE) continue;
					spots.add(new Spot(x0 + o, z, side == 0 ? 0F : 180F));
				}
			}
			if (spots.size() >= count) return spots;
		}
		List<Spot> spots = new ArrayList<>();
		for (int i = 0; i < count; i++) spots.add(new Spot(ARRIVAL_X + i, ARRIVAL_Z, 0F));
		return spots;
	}
}
