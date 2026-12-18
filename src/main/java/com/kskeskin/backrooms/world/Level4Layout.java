package com.kskeskin.backrooms.world;

/**
 * Level 4, the empty train station (Kerem's design). No trains, no people, no cars. The line runs north-south (along
 * z) forever in both directions; everything here is plain Java (no Minecraft classes) so the layout can be drawn and
 * checked outside the game. {@link #cell} says which block goes where as a single character, the chunk generator
 * turns those into block states.
 *
 * <h2>Cross-section (x, looking north)</h2>
 * <pre>
 *  x <= -18   retaining wall up to y 21, green mesh fence on top (the sides can't be seen or reached)
 *  -17        edge (coarse ground)
 *  -16..-10   track 1   (slab, anvil, slab, slab, slab, anvil, slab; anvils every block, slabs every 2nd block)
 *  -9         gap (catenary poles, overpass columns)
 *  -8..-2     track 2
 *  -1         edge
 *   0..11     main platform, 12 wide: 0/11 top slab over a 1-deep channel, 1/10 yellow line, benches; a slightly
 *             arched roof on columns over the half of the line around each overpass, lamp posts on the other half
 *   12        edge
 *   13..19    track 3
 *   20        gap
 *   21..27    track 4
 *   28        edge
 *   29..33    narrow open platform: 29 slab over channel, 30 yellow line, benches (half as many) facing the track
 *  x >= 34    retaining wall
 * </pre>
 * Heights: platform floor block y 6 (stand at 7); track bed y 5 (rails and sleepers at 6, one lower than the
 * platform); the channel under the platform edge is one lower still (air at y 5).
 *
 * <h2>Overpass ("üst kat"), about every 400 blocks</h2>
 * Spans the whole station (x -19..35, 2 into each wall), 8 deep along z: south wall, 6 inside, north wall. Floor y 14
 * (8 above the platform), 4 high inside. From the main platform two stairs go up northwards, slightly right of the
 * middle: a grey 3-wide one (4 steps, a flat block, 4 steps) and a near-black 2-wide one. They end in a small
 * protrusion on the south side of the overpass; the gates (steel block, open trapdoor, ...) stand across it, and past
 * them it opens into the long overpass. At both ends of the overpass a closed roller shutter. North wall over
 * the stairs: one row of wall, two rows of glass, looking down the line. Under the part past the gates a solid 6x6
 * block stands on the platform (3 blocks of walkway on each side) with a STAFF door (never opens) on its north face;
 * the north wall of the overpass overhangs it by one. Fluorescents every 4 blocks, across in the pattern
 * off-on-off-off-on-off.
 */
public final class Level4Layout {
	public static final int PLATFORM_Y = 6;
	public static final int FLOOR_Y = PLATFORM_Y; // players stand at FLOOR_Y + 1
	public static final int TRACK_Y = 6; // rails and sleepers
	public static final int BED_Y = 5;
	public static final int HALL_FLOOR_Y = PLATFORM_Y + 8;
	public static final int HALL_CEILING_Y = HALL_FLOOR_Y + 5;
	public static final int WALL_TOP_Y = 21;
	public static final int HEIGHT = 32;
	/** The world goes down to here (the exit stairwell winds about 30 blocks down). */
	public static final int MIN_Y = -32;

	/** Main platform 14 wide (two 7-wide platforms back to back, Kerem), the narrow one 6 wide. */
	public static final int WEST_WALL = -18, EAST_WALL = 37;
	public static final int MAIN_W = 0, MAIN_E = 13;
	public static final int THIN_W = 31;
	/** Track starts (west column of the 7-wide pattern). */
	public static final int[] TRACKS = {-16, -8, 15, 23};
	public static final int[] GAPS = {-9, 22};
	/** Columns / lamp posts: the 4th block from each edge of the main platform; the narrow one's benches and lamps on its 5th. */
	public static final int COLUMN_W = MAIN_W + 3, COLUMN_E = MAIN_E - 3, THIN_COLUMN = THIN_W + 3, THIN_BENCH = THIN_W + 4;
	/** Middle of the main platform (between x MID - 1 and MID). */
	public static final int MID = (MAIN_W + MAIN_E + 1) / 2;

	/** Overpass: x range of the end walls, z depth (0 = south wall, 7 = north wall). */
	public static final int HALL_W = WEST_WALL - 1, HALL_E = EAST_WALL + 1, HALL_DEPTH = 8;
	public static final int HALL_SPACING = 400, HALL_JITTER = 40;
	/** The block under the overpass on the main platform (3 blocks of walkway each side), and the stairs (x). */
	public static final int BLOCK_W = MAIN_W + 3, BLOCK_E = MAIN_E - 3;
	/**
	 * Going up (southwards) from right to left (Kerem): side wall, the dark 2-wide stairs, a one block divider, the
	 * grey 3-wide ones, side wall. Side walls and divider: polished andesite at the height of the steps, a glass pane
	 * on top.
	 */
	public static final int SIDE_W = BLOCK_W, DARK_W = BLOCK_W + 1, DARK_E = BLOCK_W + 2, DIVIDER_X = BLOCK_W + 3,
			GREY_W = BLOCK_W + 4, GREY_E = BLOCK_W + 6, SIDE_E = BLOCK_E;
	/** Both stairs together (with the divider). */
	public static final int STAIRS_W = DARK_W, STAIRS_E = GREY_E;
	/** Gate row inside the protrusion (h, relative to the overpass's south wall). */
	public static final int GATE_ROW = -2;
	/** The protrusion over the stairs: x (walls included) and h of its south row; the stairs end in that row. */
	public static final int BAY_W = BLOCK_W - 1, BAY_E = BLOCK_E + 1, BAY_S = -5;
	public static final int STAFF_DOOR_X = MID - 1;
	/** The overpass windows (Kerem): 20 wide, the whole inside height, in both long walls, centred on the stairs. */
	public static final int WINDOW_W = MID - 10, WINDOW_E = MID + 9;

	/**
	 * Exits (Kerem 2026-12-14): never in the overpass next to the arrival; the first one in each direction 3..4
	 * overpasses away (the 4th or 5th counting the arrival), then every 2..3 (Kerem).
	 */
	public static final int EXIT_MIN = 3, EXIT_MAX = 4;
	/**
	 * Exit stairwell behind the fire door: a one-block landing, then stairs winding down around a central pillar
	 * (3x3, one step down per block, 8 per turn) for STEPS steps; the next block is the bottom landing with the second
	 * door right beside it. No room down there.
	 */
	public static final int STEPS = 30;
	/** Ring around the pillar in (d = blocks outwards from the door, a = z offset), starting next to the landing. */
	private static final int[][] RING = {{2, 0}, {2, 1}, {3, 1}, {4, 1}, {4, 0}, {4, -1}, {3, -1}, {2, -1}};
	/** Surface block of step k (k = 0 .. STEPS; STEPS is the bottom landing). */
	public static int stepY(int k) {
		return HALL_FLOOR_Y - 1 - k;
	}
	public static final int EXIT_DOOR_ROW = 6;

	/** Spacing of things along the platform. */
	// columns 9 apart: 8 blocks between them, the roof lights over those 8 go 2 off, 1 on, 2 off, 1 on, 2 off (Kerem)
	public static final int COLUMN_EVERY = 9, BENCH_EVERY = 9, SIGN_EVERY = 27, CLOCK_EVERY = 54, LAMP_EVERY = 5, POLE_EVERY = 24;

	public static final float ARRIVAL_YAW = 0.0F; // facing south, away from the STAFF door (Kerem)

	private final long seed;
	public Level4Layout(long seed) {
		this.seed = seed;
	}

	public long seed() {
		return seed;
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
		z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return z ^ (z >>> 33);
	}

	// ---------------------------------------------------------------- overpasses

	/** z of the south wall of overpass {@code i} (overpass 0 is the arrival). */
	public int hallZ(int i) {
		if (i == 0) return 0;
		long h = mix(seed * 31 + i * 0x9E3779B97F4A7C15L);
		return i * HALL_SPACING + (int) Math.floorMod(h, 2 * HALL_JITTER + 1) - HALL_JITTER;
	}

	/** The overpass whose surroundings (stairs ... spawn rows) contain z, as {index, local h = z - hallZ}; or null. */
	public int[] hallNear(int z) {
		int i0 = Math.floorDiv(z + HALL_SPACING / 2, HALL_SPACING);
		for (int i = i0 - 1; i <= i0 + 1; i++) {
			int h = z - hallZ(i);
			if (h >= -18 && h <= 12) return new int[]{i, h};
		}
		return null;
	}

	/** Overpasses after an exit before the next one may have one: 2..3 (never two in a row). */
	public static final int EXIT_GAP_MIN = 2, EXIT_GAP_MAX = 3;

	private long rnd(int dir, int n) {
		return mix(seed ^ 0x4C4556454C34L ^ (dir * 0x9E3779B97F4A7C15L) ^ (n * 0xC2B2AE3D27D4EB4FL));
	}

	/**
	 * Which end of overpass i has an exit door: -1 west, +1 east, 0 none. In both directions the first exit is
	 * EXIT_MIN..EXIT_MAX overpasses away (1.2-1.6 km), after that more follow every 2-3 overpasses (never in two
	 * overpasses in a row, never at both ends of one), random per world.
	 */
	public int exitSide(int i) {
		if (i == 0) return 0;
		int dir = i < 0 ? -1 : 1, k = Math.abs(i);
		int at = EXIT_MIN + (int) Math.floorMod(rnd(dir, 0), EXIT_MAX - EXIT_MIN + 1);
		int n = 0;
		while (at < k) {
			n++;
			at += EXIT_GAP_MIN + (int) Math.floorMod(rnd(dir, n), EXIT_GAP_MAX - EXIT_GAP_MIN + 1);
		}
		if (at != k) return 0;
		return (rnd(dir, 1000 + n) & 1) == 0 ? -1 : 1;
	}

	/** Row (h) of the code clock: the row in front of the first step of the stairs. */
	public static final int CLOCK_H = BAY_S - 9;

	/** Index of the overpass near z, or Integer.MIN_VALUE. */
	private int hn(int z) {
		int[] n = hallNear(z);
		return n == null ? Integer.MIN_VALUE : n[0];
	}

	/** x of the keypad in overpass i (beside its exit door), or Integer.MIN_VALUE if it has no exit. */
	public int keypadX(int i) {
		int side = exitSide(i);
		return side == 0 ? Integer.MIN_VALUE : side < 0 ? HALL_W + 1 : HALL_E - 1;
	}

	/** The keypad block of an exit: {x, y, z}. */
	public int[] keypad(Exit e) {
		return new int[]{keypadX(e.hall()), HALL_FLOOR_Y + 2, hallZ(e.hall()) + HALL_DEPTH - 1};
	}

	/** The exit whose keypad is at (x, y, z), or null. */
	public Exit exitWithKeypad(int x, int y, int z) {
		int[] n = hallNear(z);
		if (n == null || y != HALL_FLOOR_Y + 2 || n[1] != HALL_DEPTH - 1 || x != keypadX(n[0])) return null;
		return exit(n[0]);
	}

	/** Time on the code clock of overpass i, in 5-minute steps 0..143 (00:00 .. 11:55), random per world. */
	public int clockTime(int i) {
		return (int) Math.floorMod(mix(seed ^ 0x434C4F434BL ^ (i * 0x9E3779B97F4A7C15L)), 144);
	}

	/** The keypad code of an exit: the time on its clock as "hhmm" (Kerem: 00..11, never 12). */
	public String code(Exit e) {
		int t = clockTime(e.hall());
		return String.format("%02d%02d", t / 12, (t % 12) * 5);
	}

	/** The overpass index whose code clock is at (x, z), for the chunk generator. */
	public int clockHall(int z) {
		return hn(z);
	}

	/** The first exit overpass going north (negative index) or south. */
	public int firstExit(int dir) {
		int i = dir;
		while (exitSide(i) == 0) i += dir;
		return i;
	}

	/** An exit: the first door (lower half at FLOOR) in the end wall of an overpass, corridor going outwards. */
	public record Exit(int hall, int x, int z, int out) {
		/** The second door (lower half): beside the bottom landing, facing away from the pillar. */
		public int[] bottomDoor() {
			int[] c = RING[STEPS % RING.length];
			int[] o = outward(c);
			return new int[]{x + out * (c[0] + o[0]), stepY(STEPS) + 1, z + c[1] + o[1]};
		}

		/** One block further: room to step through the open second door. */
		public int[] beyondBottomDoor() {
			int[] c = RING[STEPS % RING.length];
			int[] o = outward(c);
			return new int[]{x + out * (c[0] + 2 * o[0]), stepY(STEPS) + 1, z + c[1] + 2 * o[1]};
		}
	}

	public Exit exit(int i) {
		int side = exitSide(i);
		if (side == 0) return null;
		return new Exit(i, side < 0 ? HALL_W : HALL_E, hallZ(i) + EXIT_DOOR_ROW, side);
	}

	public Exit exitNorth() {
		return exit(firstExit(-1));
	}

	public Exit exitSouth() {
		return exit(firstExit(1));
	}

	/** The exit of the overpass near z, or null. */
	private Exit exitNear(int z) {
		int i0 = Math.floorDiv(z + HALL_SPACING / 2, HALL_SPACING);
		for (int i = i0 - 1; i <= i0 + 1; i++) {
			int h = z - hallZ(i);
			if (h >= -2 && h <= HALL_DEPTH + 2) return exit(i);
		}
		return null;
	}

	/** The exit whose first door is at (x, z) (lower half at HALL_FLOOR_Y + 1), or null. */
	public Exit exitWithDoor(int x, int z) {
		Exit e = exitNear(z);
		return e != null && e.x() == x && e.z() == z ? e : null;
	}

	public Exit exitWithBottomDoor(int x, int z) {
		Exit e = exitNear(z);
		if (e == null) return null;
		int[] b = e.bottomDoor();
		return b[0] == x && b[2] == z ? e : null;
	}

	/** The exit corridor (past its first door, up to and including the second door) containing (x, z), or null. */
	public Exit roomAt(int x, int z) {
		Exit e = exitNear(z);
		if (e != null) {
			int d = (x - e.x()) * e.out(), a = z - e.z();
			if (d == 1 && a == 0) return e;
			if (d >= 2 && d <= 4 && Math.abs(a) <= 1 && !(d == 3 && a == 0)) return e;
			int[] b = e.bottomDoor(), c = e.beyondBottomDoor();
			if ((x == b[0] && z == b[2]) || (x == c[0] && z == c[2])) return e;
		}
		return null;
	}

	/** Direction (d, a) from a ring cell away from the pillar (for corners: along a). */
	private static int[] outward(int[] c) {
		if (c[1] != 0) return new int[]{0, c[1]};
		return new int[]{c[0] - 3, 0};
	}

	// ---------------------------------------------------------------- arrival

	private static final int[] ARRIVAL_ORDER = {STAFF_DOOR_X, STAFF_DOOR_X + 1, STAFF_DOOR_X - 1, STAFF_DOOR_X + 2, STAFF_DOOR_X - 2, STAFF_DOOR_X + 3};

	/** Spot of the n-th arriving player: in front of the STAFF door, side by side against the wall, then a row further. */
	public int[] arrival(int n) {
		int row = n / ARRIVAL_ORDER.length;
		return new int[]{ARRIVAL_ORDER[n % ARRIVAL_ORDER.length], hallZ(0) + HALL_DEPTH - 1 + row};
	}

	// ---------------------------------------------------------------- blocks

	/*
	 * Cell characters:
	 *  ' ' air          'S' rock / fill        'W' retaining wall     'f' mesh fence (along z)
	 *  'g' ballast      'd' edge ground (gravel)        'A' rail (anvil)       'l' sleeper (slab)  'o' sleeper under a rail (planks)
	 *  'c' channel floor 'e' platform edge (top slab)  'P' platform floor  'Y' yellow line
	 *  'R' platform roof 'q' roof edge (top slab) 's' outer roof edge (bottom slab, a block lower)  'B' roof beam         'C' platform column    'L' fluorescent light
	 *  '>' bench, back to the east (sits facing west)   '<' bench, back to the west
	 *  'N' sign (left half) 'n' sign (right half)  'K' clock   '|' hanging chain (vertical)
	 *  'p' catenary pole 'i' catenary arm (bars along x)  'w' contact wire (chain along z)
	 *  'J' lamp post     'j' lamp on top of it (modern)
	 *  '{' / '}' bench leg (air; an armor stand sunk into the platform below it)   'a' bench seat (spruce trapdoor)
	 *  '^' grey stair (rising south)  '#' grey landing   'v' dark stair (rising south)  'u' stair body
	 *  'r' stair railing (glass pane along z)    'G' glass block (sides of the roof over the stairs)
	 *  'H' overpass floor 'h' overpass wall    'T' overpass ceiling   'O' overpass roof
	 *  'X' block / overpass column             'M' gate body          't' gate flap (open trapdoor)
	 *  'Q' window (glass pane along x)         'Z' roller shutter
	 *  '1' STAFF door lower  '2' STAFF door upper (face north)
	 *  'E' / 'F' exit fire door lower / upper (faces outwards)   'U' / 'V' second door lower / upper
	 *  'I' white light (exit corridor ceiling)  'k' white floor (exit corridor)
	 */
	public char cell(int x, int y, int z) {
		if (y < MIN_Y || y >= HEIGHT) return ' ';
		int[] hn = hallNear(z);
		int hall = hn == null ? Integer.MIN_VALUE : hn[0];
		int h = hn == null ? Integer.MIN_VALUE : hn[1];

		// exit corridor inside the retaining wall
		char ex = exitCell(x, y, z);
		if (ex != 0) return ex;

		// the overpass box (walls, floor, ceiling, roof, inside)
		if (hn != null && h >= 0 && h < HALL_DEPTH && x >= HALL_W && x <= HALL_E && y >= HALL_FLOOR_Y && y <= HALL_CEILING_Y + 1) {
			return hallCell(hall, x, y, h);
		}

		// the protrusion over the stairs, with the gates
		if (hn != null && h >= BAY_S && h < 0 && x >= BAY_W && x <= BAY_E && y >= HALL_FLOOR_Y && y <= HALL_CEILING_Y + 1) {
			char b = bayCell(x, y, h);
			if (b != 0) return b;
		}

		// retaining walls
		if (x <= WEST_WALL || x >= EAST_WALL) {
			if (y <= WALL_TOP_Y) return 'W';
			if ((x == WEST_WALL || x == EAST_WALL) && y <= WALL_TOP_Y + 2) return 'f';
			return ' ';
		}
		if (y <= 4) return y < 0 ? 'W' : 'S';

		// the platform roof over the stairs rises with them (Kerem), glass walls on both sides so nobody gets onto it
		if (hn != null) {
			char r = stairRoof(x, y, z, h);
			if (r != 0) return r;
		}

		// the stairs, the block and the columns under the overpass
		if (hn != null) {
			char s = underHall(x, y, h);
			if (s != 0) return s;
		}

		// platforms
		if (x >= MAIN_W && x <= MAIN_E) return mainPlatform(x, y, z, h);
		if (x >= THIN_W) return thinPlatform(x, y, z, h);

		// tracks
		return trackCell(x, y, z, h);
	}

	private static boolean nearHall(int h) {
		return h >= -16 && h <= 10;
	}

	private char trackCell(int x, int y, int z, int h) {
		if (y == BED_Y) {
			for (int g : GAPS) if (x == g) return 'g';
			for (int t : TRACKS) {
				if (x < t || x > t + 6) continue;
				// under the rail on every sleeper row a full block of the sleeper's wood: the rail sits on the sleeper
				int c = x - t;
				if ((c == 1 || c == 5) && Math.floorMod(z, 2) == 0) return 'o';
				return 'g';
			}
			return 'd';
		}
		if (y < BED_Y) return 'S';
		if (y == TRACK_Y) {
			for (int t : TRACKS) {
				int c = x - t;
				if (c < 0 || c > 6) continue;
				if (c == 1 || c == 5) return 'A';
				return Math.floorMod(z, 2) == 0 ? 'l' : ' ';
			}
		}
		// overhead line: wires over the middle of each track, poles in the gaps with arms over both tracks
		int wireY = 12, armY = 13;
		for (int t : TRACKS) if (x == t + 3 && y == wireY) return 'w';
		boolean poleRow = Math.floorMod(z, POLE_EVERY) == POLE_EVERY / 2;
		if (poleRow) {
			for (int g : GAPS) {
				if (x == g && y >= TRACK_Y && y <= armY) return 'p';
				if (y == armY && Math.abs(x - g) <= 5) return 'i';
			}
		}
		return ' ';
	}

	/** Half the line has a roof over the main platform: the half around each overpass (the one with the stairs). */
	public static final int ROOF_HALF_LENGTH = HALL_SPACING / 4;

	/** Height of the platform roof (its middle). */
	public static final int ROOF_Y = 12;

	public boolean roofed(int z) {
		int i0 = Math.floorDiv(z + HALL_SPACING / 2, HALL_SPACING);
		for (int i = i0 - 1; i <= i0 + 1; i++) {
			if (Math.abs(z - (hallZ(i) + HALL_DEPTH / 2)) <= ROOF_HALF_LENGTH) return true;
		}
		return false;
	}

	private char mainPlatform(int x, int y, int z, int h) {
		boolean edge = x == MAIN_W || x == MAIN_E;
		// the channel under the edge (Kerem): steps facing the tracks, rain water in the rest of it
		if (y == BED_Y) return edge ? (x == MAIN_W ? '(' : ')') : 'S';
		if (y < BED_Y) return 'S';
		if (y == PLATFORM_Y) return edge ? 'e' : (x == MAIN_W + 1 || x == MAIN_E - 1) ? 'Y' : 'P';
		boolean near = nearHall(h);
		boolean roof = roofed(z);
		// exit overpasses only (Kerem): a platform clock hanging in front of the stairs, in line with the divider
		// between them; the time it shows is the code of the exit door's keypad
		if (h == CLOCK_H && x == DIVIDER_X && (y == 10 || y == 11) && exitSide(hn(z)) != 0) return y == 10 ? '9' : '|';
		int zr = Math.floorMod(z, COLUMN_EVERY);
		boolean underHall = h >= 0 && h < HALL_DEPTH;
		// the stair opening (and the protrusion over it) stays free of roof
		boolean stairOpening = h >= BAY_S - 8 && h < 0 && x >= (h >= BAY_S ? BAY_W : BLOCK_W) && x <= (h >= BAY_S ? BAY_E : BLOCK_E);
		if (underHall || stairOpening) return ' ';
		int fromEdge = Math.min(x - MAIN_W, MAIN_E - x);
		if (roof) {
			// 12 wide, slightly arched: the middle at y 12, the two outer blocks on each side half a block and a block lower
			if (y == ROOF_Y) {
				if (fromEdge <= 1) return ' ';
				// two rows of lights, 1 in from the roof's flat edges (6 blocks between them), along the line
				// between two columns: 2 off, 1 on, 2 off, 1 on, 2 off (Kerem)
				if (roofLight(x, zr)) return 'L';
				return 'R';
			}
			if (y == 11) {
				if (fromEdge == 1) return 'q';
				if (fromEdge == 0) return 's';
				if (!near && zr == 0) return 'B';
			}
			if (y > 12) return ' ';
			if (!near) {
				// the roof stands on the columns
				if (zr == 0 && (x == COLUMN_W || x == COLUMN_E) && y >= 7 && y < ROOF_Y) return 'C';
				// clock under a beam, in the middle (the model hangs half into the block to the west)
				if (y == 10 && x == MID && Math.floorMod(z, CLOCK_EVERY) == CLOCK_EVERY / 2 && zr == 0) return 'K';
				// track signs, hanging on chains
				if (Math.floorMod(z, SIGN_EVERY) == SIGN_EVERY / 2 && (x == MID - 1 || x == MID)) {
					if (y == 11) return '|';
					if (y == 10) return x == MID - 1 ? 'N' : 'n';
				}
			}
		} else if (!near && zr == 0 && (x == COLUMN_W || x == COLUMN_E)) {
			// no roof: lamp posts where the columns would be (4 posts, a modern lamp on top)
			if (y >= 7 && y <= 10) return 'J';
			if (y == 11) return 'j';
		}
		if (!near && (x == MID - 1 || x == MID)) {
			// benches back to back in the middle, 3 long, between the columns
			char b = bench(y, Math.floorMod(z, BENCH_EVERY));
			if (b != 0) return b;
		}
		return ' ';
	}

	private char thinPlatform(int x, int y, int z, int h) {
		boolean edge = x == THIN_W;
		if (y == BED_Y) return edge ? '(' : 'S';
		if (y < BED_Y) return 'S';
		if (y == PLATFORM_Y) return edge ? 'e' : x == THIN_W + 1 ? 'Y' : 'P';
		if (nearHall(h)) return ' ';
		int br = Math.floorMod(z, 2 * BENCH_EVERY);
		// benches lined up with every other bench of the main platform, on its 5th block
		if (x == THIN_BENCH) {
			char b = bench(y, br);
			if (b != 0) return b;
		}
		// lamp posts between them
		if (x == THIN_BENCH && br == 13) {
			if (y >= 7 && y <= 10) return 'J';
			if (y == 11) return 'j';
		}
		return ' ';
	}

	/** Roof light here? x on the column lines, zr = z within the column spacing. */
	private static boolean roofLight(int x, int zr) {
		return (x == COLUMN_W || x == COLUMN_E) && (zr == 3 || zr == 6);
	}

	/**
	 * A bench (Kerem, 2026-12-18): 3 long, three closed spruce trapdoors as the seat; under its two ends an armor stand
	 * sunk one block into the platform is the leg ('{' / '}' mark where: the cells stay air, the chunk generator puts
	 * the stands there).
	 */
	private static char bench(int y, int along) {
		if (along < 3 || along > 5) return 0;
		if (y == 7) return along == 3 ? '{' : along == 5 ? '}' : ' ';
		if (y == 8) return 'a';
		return 0;
	}

	/** Top block of the grey stairs in stair row hs (-9 .. -1, the top step in the overpass's protrusion). */
	private static int greyTop(int hs) {
		return hs <= -6 ? PLATFORM_Y + 1 + (hs + 9) : hs == -5 ? PLATFORM_Y + 4 : PLATFORM_Y + 5 + (hs + 4);
	}

	/** Top block of the dark stairs in stair row hs (the platform below their first step). */
	private static int darkTop(int hs) {
		return hs >= -8 ? PLATFORM_Y + 1 + (hs + 8) : PLATFORM_Y;
	}

	/** Highest step of either stairs in stair row hs. */
	private static int stairTop(int hs) {
		return Math.max(greyTop(hs), darkTop(hs));
	}

	/**
	 * Over the stairs (outside the protrusion) the platform roof steps up with them, as high above the steps as it is
	 * above the platform (6 blocks), over the stair opening (x 3..8); full glass blocks at x 2 and 9 close the sides
	 * between the normal roof and the raised one.
	 */
	private char stairRoof(int x, int y, int z, int h) {
		int hs = h - (BAY_S + 1);
		if (hs < -9 || hs > -2 || x < BLOCK_W - 1 || x > BLOCK_E + 1 || y <= ROOF_Y || !roofed(z)) return 0;
		int top = stairTop(hs) + (ROOF_Y - PLATFORM_Y);
		if (x >= BLOCK_W && x <= BLOCK_E) return y == top ? (roofLight(x, Math.floorMod(z, COLUMN_EVERY)) ? 'L' : 'R') : 0;
		return y <= top ? 'G' : 0;
	}

	/** Stairs, the 6x6 block with the STAFF door, and the overpass columns (h = z - hallZ). */
	private char underHall(int x, int y, int h) {
		if (y < TRACK_Y || y > HALL_FLOOR_Y + 1) return 0;
		if (y >= HALL_FLOOR_Y && h >= 0) return 0;
		// columns of the overpass: in the gaps between the tracks, on the narrow platform (from the track bed up)
		if ((h == 1 || h == HALL_DEPTH - 2) && (x == GAPS[0] || x == GAPS[1] || x == THIN_COLUMN)) {
			return y > (x == THIN_COLUMN ? PLATFORM_Y : BED_Y) ? 'X' : 0;
		}
		if (y < PLATFORM_Y + 1) return 0;
		// the block: x BLOCK_W..BLOCK_E, under the overpass inside rows 1..6 (the north wall row 7 overhangs it by one)
		// (row 0, under the top of the stairs, is part of the stair body)
		if (x >= BLOCK_W && x <= BLOCK_E && h == 0) return 'u';
		if (x >= BLOCK_W && x <= BLOCK_E && h >= 1 && h <= HALL_DEPTH - 2) {
			if (h == HALL_DEPTH - 2 && x == STAFF_DOOR_X && (y == 7 || y == 8)) return y == 7 ? '1' : '2';
			return 'X';
		}
		// lights under the overpass floor over the walkways
		if (y == HALL_FLOOR_Y - 1 && h == 3 && (x == MAIN_W + 1 || x == MAIN_E - 1)) return 'L';
		// under the protrusion: the stair body carries it
		if (h > BAY_S && h < 0 && x >= BLOCK_W && x <= BLOCK_E) return y < HALL_FLOOR_Y ? 'u' : 0;
		// stairs (rising south, towards the overpass: the top step in the south row of the protrusion)
		h -= BAY_S + 1;
		if (h < 0 && h >= -9) {
			if (x >= GREY_W && x <= GREY_E) {
				// grey, 3 wide: 4 steps (h -9..-6), a flat block (h -5), 4 steps (h -4..-1)
				int top = greyTop(h);
				if (y == top) return h == -5 ? '#' : '^';
				return y < top ? 'u' : ' ';
			}
			if (x >= DARK_W && x <= DARK_E && h >= -8) {
				// near-black, 2 wide, straight up: 8 steps (h -8..-1)
				int top = darkTop(h);
				if (y == top) return 'v';
				return y < top ? 'u' : ' ';
			}
			if (x == SIDE_W || x == DIVIDER_X || x == SIDE_E) {
				// side walls and the divider: polished andesite as high as the steps beside them (the divider and the
				// grey side go with the longer grey stairs), a glass pane on top
				int top = x == SIDE_W ? Math.max(darkTop(h), PLATFORM_Y + 1) : greyTop(h);
				if (y <= top) return '#';
				if (y == top + 1 && h < -1) return 'r';
				return ' ';
			}
		}
		return 0;
	}

	private char hallCell(int hall, int x, int y, int h) {
		boolean endWall = x == HALL_W || x == HALL_E;
		boolean sideWall = h == 0 || h == HALL_DEPTH - 1;
		if (y == HALL_FLOOR_Y) return 'H';
		if (y == HALL_CEILING_Y + 1) return 'O';
		if (y == HALL_CEILING_Y) {
			if (sideWall || endWall) return 'h';
			// fluorescents every 4 blocks; across: off, on, off, off, on, off
			if ((h == 2 || h == 5) && Math.floorMod(x, 4) == 0) return 'L';
			return 'T';
		}
		int ry = y - HALL_FLOOR_Y; // 1..4 inside
		if (endWall) {
			int side = x == HALL_W ? -1 : 1;
			boolean exitHere = exitSide(hall) == side;
			if (exitHere && h == EXIT_DOOR_ROW && (ry == 1 || ry == 2)) return ry == 1 ? 'E' : 'F';
			// the closed roller shutter
			if (h >= 2 && h <= 5) return 'Z'; // 4 wide, the whole height
			return 'h';
		}
		// the keypad of an exit door (Kerem): on the long wall right beside it, at eye level
		if (h == HALL_DEPTH - 1 && ry == 2 && x == keypadX(hall)) return '8';
		if (h == 0) {
			// open to the protrusion (past the gates); the rest of the 20 wide window
			if (x > BAY_W && x < BAY_E && ry <= 3) return ' ';
			if (x >= BAY_W && x <= BAY_E) return 'h';
			if (x >= WINDOW_W && x <= WINDOW_E) return 'Q';
			return 'h';
		}
		if (h == HALL_DEPTH - 1) {
			// window looking north down the line: 20 wide, the whole inside height (Kerem)
			if (x >= WINDOW_W && x <= WINDOW_E) return 'Q';
			return 'h';
		}
		// at both ends: a pillar in each corner beside the roller shutter (not in front of an exit door), and the
		// shutter's box along the ceiling
		int inEnd = x == HALL_W + 1 ? -1 : x == HALL_E - 1 ? 1 : 0;
		if (inEnd != 0) {
			boolean exitHere = exitSide(hall) == inEnd;
			if (h == 1 || (h == HALL_DEPTH - 2 && !(exitHere && EXIT_DOOR_ROW == HALL_DEPTH - 2))) return 'h';
			if (ry == 4 && h >= 2 && h <= 5) return 'Z';
		}
		return ' ';
	}

	/**
	 * The protrusion on the south side of the overpass where the stairs arrive: walls at x 2 and 9, the stairs come in
	 * through its south row, the gates stand across it, past them it opens into the long overpass.
	 */
	private char bayCell(int x, int y, int h) {
		if (y == HALL_CEILING_Y + 1) return 'O';
		boolean wall = x == BAY_W || x == BAY_E || h == BAY_S;
		if (y == HALL_CEILING_Y) {
			if (wall) return 'h';
			return (h == -3 && (x == BLOCK_W + 1 || x == BLOCK_E - 1)) ? 'L' : 'T';
		}
		if (y == HALL_FLOOR_Y) {
			if (h == BAY_S && x >= STAIRS_W && x <= STAIRS_E) return 0; // the top steps
			return 'H';
		}
		int ry = y - HALL_FLOOR_Y;
		if (h == BAY_S) {
			// open over the stairs; beside them (above the side wall) one row of wall and two of glass
			if (x >= STAIRS_W && x <= STAIRS_E && ry <= 3) return ' ';
			if ((x == SIDE_W || x == SIDE_E) && (ry == 2 || ry == 3)) return 'Q';
			return 'h';
		}
		if (wall) return 'h';
		if (h == GATE_ROW && ry == 1) return Math.floorMod(x, 2) == 0 ? 'M' : 't';
		return ' ';
	}

	/**
	 * Exit stairwell, inside the retaining wall: landing (d 1), the winding stairs around the pillar (d 3, a 0; one light
	 * set into it, near the bottom), the bottom landing and the second door. Stair chars: '5' rising north, '6' east, '7' south, '4' west.
	 */
	private char exitCell(int x, int y, int z) {
		if (x > HALL_W && x < HALL_E) return 0;
		Exit e = exitNear(z);
		if (e == null) return 0;
		int d = (x - e.x()) * e.out();
		int a = z - e.z();
		if (d < 1 || d > 6 || Math.abs(a) > 4) return 0;
		int top = HALL_FLOOR_Y + 4; // ceiling of the landing / top of the well
		if (y > top || y < stepY(STEPS) - 1) return 0;
		if (d == 1 && a == 0) {
			if (y == HALL_FLOOR_Y) return 'k';
			if (y == top) return 'W';
			return y > HALL_FLOOR_Y ? ' ' : 'W';
		}
		if (d == 3 && a == 0) {
			// the pillar; its only light (Kerem): the 4th block up from the bottom landing's floor
			return y == stepY(STEPS) + 4 ? 'I' : 'W';
		}
		int[] b = e.bottomDoor(), c = e.beyondBottomDoor();
		if (x == b[0] && z == b[2] && (y == b[1] || y == b[1] + 1)) return y == b[1] ? 'U' : 'V';
		if (x == c[0] && z == c[2] && (y == c[1] || y == c[1] + 1)) return ' ';
		for (int r = 0; r < RING.length; r++) {
			if (RING[r][0] != d || RING[r][1] != a) continue;
			// the steps in this column of the ring: r, r + 8, r + 16 ...
			for (int k = r; k <= STEPS; k += RING.length) {
				int sy = stepY(k);
				if (y == sy) {
					if (k == STEPS) return 'k';
					int[] prev = k == 0 ? new int[]{1, 0} : RING[(k + RING.length - 1) % RING.length];
					int pd = prev[0] - d, pa = prev[1] - a;
					int px = pd * e.out();
					return px > 0 ? '6' : px < 0 ? '4' : pa > 0 ? '7' : '5';
				}
				int above = k - RING.length < 0 ? top : stepY(k - RING.length) - 1;
				if (y > sy && y <= above) return y == top ? 'W' : ' ';
			}
			return 'W';
		}
		return 'W';
	}
}
