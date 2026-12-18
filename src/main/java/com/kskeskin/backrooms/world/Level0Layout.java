package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure (Minecraft-independent) layout generator for Level 0.
 *
 * <h2>How it works</h2>
 * The infinite floor is cut into <b>regions</b> of 8x8 <b>cells</b>; a cell is 8 blocks wide
 * (7 blocks of floor plus a 1 block wall line it shares with its neighbour), so a region is 64x64
 * blocks = exactly 4x4 chunks. Every region is generated on its own from (world seed, region x, region z),
 * so the world is infinite, seamless and identical for every player in multiplayer.
 *
 * <ol>
 *   <li>Each region picks a <b>zone type</b>: MAZE (tight yellow corridors, dead ends),
 *       ROOMS (clusters of rooms joined by doorways) or HALL (huge open areas with pillars).</li>
 *   <li>A random <b>spanning tree</b> (randomised Kruskal) is built over the 64 cells. Tree edges are
 *       always passable, so <i>every cell of a region is reachable from every other cell</i>.</li>
 *   <li>Extra walls are removed ("braiding") depending on the zone, which creates loops,
 *       i.e. several alternative routes, while leaving some dead ends.</li>
 *   <li>Rooms: rectangles of cells get their inner walls removed.</li>
 *   <li>Each region always opens <b>at least two</b> passages through its west and its north border,
 *       so neighbouring regions are always connected, with more than one route.</li>
 *   <li>Wall line crossings become pillars; open areas also get thick 2x2 free-standing pillars.</li>
 *   <li>Every cell has four fluorescent ceiling lights, 4 blocks apart (a few are broken/dark).</li>
 *   <li>About one region in three has an <b>exit door</b> in one of its walls.</li>
 * </ol>
 * Because each region is internally connected and every region border has 2+ openings, the whole
 * infinite level is a single connected graph with loops: from any spot there are always several
 * different paths to every exit.
 */
public final class Level0Layout {
	public static final int CELL = 8;
	public static final int CELLS = 8;
	public static final int REGION = CELL * CELLS; // 64 blocks = 4 chunks
	public static final int CENTER = CELL / 2;

	public enum Zone { MAZE, ROOMS, HALL }

	/** State of a wall segment between two cells. */
	public enum Edge {
		WALL, OPEN, DOOR;

		public boolean passable() {
			return this != WALL;
		}
	}

	public enum Column { FLOOR, WALL, DOORWAY, EXIT, ROOM, ROOM_SHELL }

	public enum Ceiling { TILE, LIGHT, BROKEN_LIGHT, FLICKERING_LIGHT, NERVOUS_LIGHT, ROOM_LIGHT }

	/** Generated data for one region. */
	public static final class Region {
		public final Zone zone;
		/** v[cx][cz]: vertical wall at local x = cx*CELL, between cell (cx-1,cz) and (cx,cz). cx=0 is the west border. */
		public final Edge[][] v = new Edge[CELLS][CELLS];
		/** h[cx][cz]: horizontal wall at local z = cz*CELL, between cell (cx,cz-1) and (cx,cz). cz=0 is the north border. */
		public final Edge[][] h = new Edge[CELLS][CELLS];
		public final boolean[][] freePillar = new boolean[CELLS][CELLS];
		public final Ceiling[][] light = new Ceiling[CELLS][CELLS];
		/** Exit door: -1 if none, otherwise vertical (true) or horizontal edge index. */
		public int exitCx = -1, exitCz = -1;
		public boolean exitVertical;
		/** Direction from the door into the white room. */
		public int intoX, intoZ;
		/**
		 * The cell behind the exit door is sealed: walls on all four sides, solid inside except for the white
		 * room, so from everywhere else it just looks like an ordinary block of walls. -1 if none.
		 */
		public int sealedCx = -1, sealedCz = -1;

		public boolean isSealed(int cx, int cz) {
			return cx == sealedCx && cz == sealedCz;
		}

		Region(Zone zone) {
			this.zone = zone;
		}
	}

	private final long seed;
	private final ConcurrentHashMap<Long, Region> cache = new ConcurrentHashMap<>();

	public Level0Layout(long seed) {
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
		return mix(seed ^ mix(a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt));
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

	private Zone zoneFor(int rx, int rz) {
		// Zones are chosen per 2x2 region "district" with a per-region twist, so similar areas clump together.
		long d = hash(Math.floorDiv(rx, 2), Math.floorDiv(rz, 2), 11);
		long own = hash(rx, rz, 12);
		int roll = (int) Math.floorMod(d, 100);
		if (Math.floorMod(own, 100) < 25) roll = (int) Math.floorMod(own >>> 8, 100);
		if (roll < 45) return Zone.MAZE;
		if (roll < 90) return Zone.ROOMS;
		return Zone.HALL;
	}

	private Region generate(int rx, int rz) {
		Random rnd = new Random(hash(rx, rz, 1));
		Zone zone = zoneFor(rx, rz);
		Region r = new Region(zone);
		// Exit door in roughly one region of three (64x64 blocks each). Exploring a maze you uncover about
		// 1000 m2 a minute, i.e. a door every ~10-15 minutes. No doors in the 3x3 regions around the landing
		// area (region 0,0), so the first one takes a while. The cell behind the door is taken out of the maze
		// (never on the region border, so the maze of the region stays connected around it).
		boolean hasExit = Math.floorMod(hash(rx, rz, 99), 3) == 0 && !(Math.abs(rx) <= 1 && Math.abs(rz) <= 1);
		Random exitRnd = new Random(hash(rx, rz, 98));
		if (hasExit) {
			r.sealedCx = 1 + exitRnd.nextInt(CELLS - 2);
			r.sealedCz = 1 + exitRnd.nextInt(CELLS - 2);
		}

		for (int a = 0; a < CELLS; a++) {
			for (int b = 0; b < CELLS; b++) {
				r.v[a][b] = Edge.WALL;
				r.h[a][b] = Edge.WALL;
			}
		}

		// 1) spanning tree over internal edges (randomised Kruskal)
		List<int[]> edges = new ArrayList<>();
		for (int cx = 0; cx < CELLS; cx++) {
			for (int cz = 0; cz < CELLS; cz++) {
				if (cx > 0) edges.add(new int[]{0, cx, cz}); // vertical edge v[cx][cz]
				if (cz > 0) edges.add(new int[]{1, cx, cz}); // horizontal edge h[cx][cz]
			}
		}
		Collections.shuffle(edges, rnd);
		int[] parent = new int[CELLS * CELLS];
		for (int i = 0; i < parent.length; i++) parent[i] = i;
		boolean[] inTree = new boolean[edges.size()];
		for (int i = 0; i < edges.size(); i++) {
			int[] e = edges.get(i);
			if (touchesSealed(r, e)) continue;
			int a = e[1] * CELLS + e[2];
			int b = e[0] == 0 ? (e[1] - 1) * CELLS + e[2] : e[1] * CELLS + (e[2] - 1);
			int ra = find(parent, a), rb = find(parent, b);
			if (ra != rb) {
				parent[ra] = rb;
				inTree[i] = true;
			}
		}

		// doorways keep wall pieces on both sides, so they break up long sightlines
		double doorChance = switch (zone) {
			case MAZE -> 0.55;
			case ROOMS -> 0.8;
			case HALL -> 0.25;
		};
		double braid = switch (zone) {
			case MAZE -> 0.08;
			case ROOMS -> 0.12;
			case HALL -> 0.55;
		};

		for (int i = 0; i < edges.size(); i++) {
			int[] e = edges.get(i);
			Edge state;
			if (touchesSealed(r, e)) {
				state = Edge.WALL;
			} else if (inTree[i] || rnd.nextDouble() < braid) {
				state = rnd.nextDouble() < doorChance ? Edge.DOOR : Edge.OPEN;
			} else {
				state = Edge.WALL;
			}
			set(r, e, state);
		}

		// 2) rooms: carve rectangles of cells (only ever removes walls -> connectivity preserved)
		int rooms = switch (zone) {
			case MAZE -> rnd.nextInt(2);
			case ROOMS -> 2 + rnd.nextInt(2);
			case HALL -> 2;
		};
		for (int i = 0; i < rooms; i++) {
			int w = 2 + rnd.nextInt(zone == Zone.HALL ? 3 : 2), d = 2 + rnd.nextInt(zone == Zone.HALL ? 3 : 2);
			int x0 = rnd.nextInt(CELLS - w + 1), z0 = rnd.nextInt(CELLS - d + 1);
			for (int cx = x0; cx < x0 + w; cx++) {
				for (int cz = z0; cz < z0 + d; cz++) {
					if (cx > x0 && !r.isSealed(cx, cz) && !r.isSealed(cx - 1, cz)) r.v[cx][cz] = Edge.OPEN;
					if (cz > z0 && !r.isSealed(cx, cz) && !r.isSealed(cx, cz - 1)) r.h[cx][cz] = Edge.OPEN;
				}
			}
		}

		// 3) borders: west (v[0][*]) and north (h[*][0]) are owned by this region.
		openBorder(rnd, r.v, true, zone);
		openBorder(rnd, r.h, false, zone);

		// 4) free standing pillars and lights
		double pillar = switch (zone) {
			case MAZE -> 0.4;
			case ROOMS -> 0.55;
			case HALL -> 0.7;
		};
		for (int a = 0; a < CELLS; a++) {
			for (int b = 0; b < CELLS; b++) {
				r.freePillar[a][b] = rnd.nextDouble() < pillar;
				double l = rnd.nextDouble();
				r.light[a][b] = l < 0.93 ? Ceiling.LIGHT : Ceiling.BROKEN_LIGHT;
			}
		}

		// 5) the exit door: in one of the four walls of the sealed cell, opening from the cell next to it
		if (hasExit) {
			int side = exitRnd.nextInt(4); // 0 = west wall, 1 = east, 2 = north, 3 = south of the sealed cell
			int sx = r.sealedCx, sz = r.sealedCz;
			r.exitVertical = side < 2;
			r.exitCx = side == 1 ? sx + 1 : sx;
			r.exitCz = side == 3 ? sz + 1 : sz;
			// the door looks into the sealed cell
			r.intoX = side == 0 ? 1 : side == 1 ? -1 : 0;
			r.intoZ = side == 2 ? 1 : side == 3 ? -1 : 0;
		}
		return r;
	}

	private static void openBorder(Random rnd, Edge[][] arr, boolean vertical, Zone zone) {
		double extra = zone == Zone.HALL ? 0.4 : zone == Zone.ROOMS ? 0.15 : 0.08;
		List<Integer> idx = new ArrayList<>();
		for (int i = 0; i < CELLS; i++) idx.add(i);
		Collections.shuffle(idx, rnd);
		int guaranteed = 2 + rnd.nextInt(2);
		for (int k = 0; k < CELLS; k++) {
			int i = idx.get(k);
			boolean open = k < guaranteed || rnd.nextDouble() < extra;
			Edge state = open ? (rnd.nextDouble() < 0.5 ? Edge.DOOR : Edge.OPEN) : Edge.WALL;
			if (vertical) arr[0][i] = state;
			else arr[i][0] = state;
		}
	}

	/** Does internal edge {@code e} (as in the spanning tree list) belong to the sealed cell? */
	private static boolean touchesSealed(Region r, int[] e) {
		if (r.sealedCx < 0) return false;
		if (r.isSealed(e[1], e[2])) return true;
		return e[0] == 0 ? r.isSealed(e[1] - 1, e[2]) : r.isSealed(e[1], e[2] - 1);
	}

	private static void set(Region r, int[] e, Edge state) {
		if (e[0] == 0) r.v[e[1]][e[2]] = state;
		else r.h[e[1]][e[2]] = state;
	}

	private static int find(int[] p, int i) {
		while (p[i] != i) {
			p[i] = p[p[i]];
			i = p[i];
		}
		return i;
	}

	// ---------------------------------------------------------------- block level queries

	/** Edge of the vertical wall line at world x (x % CELL == 0) for the cell row containing z. */
	private Edge verticalEdgeAt(int x, int z) {
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		int lx = x - rx * REGION, lz = z - rz * REGION;
		return region(rx, rz).v[lx / CELL][lz / CELL];
	}

	private Edge horizontalEdgeAt(int x, int z) {
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		int lx = x - rx * REGION, lz = z - rz * REGION;
		return region(rx, rz).h[lx / CELL][lz / CELL];
	}

	/**
	 * Behind every exit door is a sealed 3x3 white room (see {@link WhiteRoom}); from the outside it is just a
	 * block of wall in the cell behind the door, which can only be entered through the door.
	 * The door faces east (vertical walls) or south (horizontal walls): the room lies west / north of it.
	 */
	public int roomPart(int x, int z) {
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		Region r = region(rx, rz);
		if (r.exitCx < 0) return WhiteRoom.NONE;
		int ex = rx * REGION + r.exitCx * CELL, ez = rz * REGION + r.exitCz * CELL;
		if (r.exitVertical) return WhiteRoom.classify(x, z, ex, ez + CENTER, r.intoX, 0);
		return WhiteRoom.classify(x, z, ex + CENTER, ez, 0, r.intoZ);
	}

	/** Is (x, z) inside the sealed cell behind an exit door (solid, apart from the white room)? */
	private boolean inSealedCell(int x, int z) {
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		Region r = region(rx, rz);
		if (r.sealedCx < 0) return false;
		return Math.floorDiv(x - rx * REGION, CELL) == r.sealedCx && Math.floorDiv(z - rz * REGION, CELL) == r.sealedCz;
	}

	/** The exit door of the region containing (x, z) as {doorX, doorZ, intoX, intoZ}, or null. */
	public int @org.jspecify.annotations.Nullable [] exitDoor(int x, int z) {
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		Region r = region(rx, rz);
		if (r.exitCx < 0) return null;
		int ex = rx * REGION + r.exitCx * CELL, ez = rz * REGION + r.exitCz * CELL;
		return r.exitVertical ? new int[]{ex, ez + CENTER, r.intoX, 0} : new int[]{ex + CENTER, ez, 0, r.intoZ};
	}

	/**
	 * The lamps on the open side of an exit (door from {@link #exitDoor}) that keep flickering, nearest first
	 * (Kerem 2026-12-18: 5 of them). Lamps in the cell right in front of the exit come first among equally near ones.
	 * Each as {x, z}.
	 */
	public List<int[]> exitLamps(int[] door) {
		int dx = door[0], dz = door[1], ix = door[2], iz = door[3];
		int fcx = Math.floorDiv(dx - ix, CELL), fcz = Math.floorDiv(dz - iz, CELL);
		List<long[]> found = new ArrayList<>();
		for (int x = dx - 16; x <= dx + 16; x++) {
			for (int z = dz - 16; z <= dz + 16; z++) {
				if ((x - dx) * -ix + (z - dz) * -iz < 1) continue;
				if (ceiling(x, z) != Ceiling.LIGHT) continue;
				long d2 = (long) (x - dx) * (x - dx) + (long) (z - dz) * (z - dz);
				boolean front = Math.floorDiv(x, CELL) == fcx && Math.floorDiv(z, CELL) == fcz;
				found.add(new long[]{d2, front ? 0 : 1, hash(x, z, 211) & 0xFFFF, x, z});
			}
		}
		found.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : a[1] != b[1] ? Long.compare(a[1], b[1]) : Long.compare(a[2], b[2]));
		List<int[]> lamps = new ArrayList<>();
		for (int i = 0; i < Math.min(5, found.size()); i++) lamps.add(new int[]{(int) found.get(i)[3], (int) found.get(i)[4]});
		return lamps;
	}

	/** No exit mark at this column (see {@link #exitLat}). */
	public static final int NO_MARK = Integer.MIN_VALUE;

	/**
	 * Sideways offset of (x, z) from the exit of its region along the exit's wall line, as seen by someone standing in
	 * front of it (negative = to their left), if it is within 3 blocks; otherwise {@link #NO_MARK}. 0 is the exit itself.
	 * Those wall blocks carry the red arrows and ring (Kerem 2026-12-18).
	 */
	public int exitLat(int x, int z) {
		int[] d = exitDoor(x, z);
		if (d == null) return NO_MARK;
		int lat;
		if (d[2] != 0) {
			if (x != d[0]) return NO_MARK;
			lat = (z - d[1]) * d[2];
		} else {
			if (z != d[1]) return NO_MARK;
			lat = -(x - d[0]) * d[3];
		}
		return Math.abs(lat) <= 3 ? lat : NO_MARK;
	}

	/** Is the node (wall line crossing) at world (nx, nz) free of walls and marked for a thick pillar? */
	private boolean freePillarAt(int nx, int nz) {
		if (verticalEdgeAt(nx, nz + 1) != Edge.OPEN || verticalEdgeAt(nx, nz - 1) != Edge.OPEN
				|| horizontalEdgeAt(nx + 1, nz) != Edge.OPEN || horizontalEdgeAt(nx - 1, nz) != Edge.OPEN) return false;
		int rx = Math.floorDiv(nx, REGION), rz = Math.floorDiv(nz, REGION);
		return region(rx, rz).freePillar[(nx - rx * REGION) / CELL][(nz - rz * REGION) / CELL];
	}

	/** What occupies the column at world (x, z) between floor and ceiling. */
	public Column column(int x, int z) {
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		int part = roomPart(x, z);
		if (part == WhiteRoom.INTERIOR) return Column.ROOM;
		if (WhiteRoom.isShell(part)) return Column.ROOM_SHELL;
		if (part == WhiteRoom.CORNER) return Column.WALL;
		if (inSealedCell(x, z) && part != WhiteRoom.DOOR) return Column.WALL;
		// thick 2x2 pillars standing on free wall crossings
		if (ox <= 1 && oz <= 1 && freePillarAt(x - ox, z - oz)) return Column.WALL;
		if (ox == 0 && oz == 0) {
			// a crossing is solid if any adjoining wall stands (doorways keep wall blocks next to it)
			boolean wall = verticalEdgeAt(x, z + 1) != Edge.OPEN || verticalEdgeAt(x, z - 1) != Edge.OPEN
					|| horizontalEdgeAt(x + 1, z) != Edge.OPEN || horizontalEdgeAt(x - 1, z) != Edge.OPEN;
			return wall ? Column.WALL : Column.FLOOR;
		}
		if (ox == 0 || oz == 0) {
			boolean vertical = ox == 0;
			Edge e = vertical ? verticalEdgeAt(x, z) : horizontalEdgeAt(x, z);
			int along = vertical ? oz : ox; // 1..CELL-1
			if (e == Edge.OPEN) return Column.FLOOR;
			if (e == Edge.DOOR) return (along >= CENTER - 1 && along <= CENTER + 1) ? Column.DOORWAY : Column.WALL;
			// solid wall: maybe the exit door of this region
			int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
			Region r = region(rx, rz);
			if (r.exitCx >= 0 && r.exitVertical == vertical && along == CENTER) {
				int cx = (x - rx * REGION) / CELL, cz = (z - rz * REGION) / CELL;
				if (cx == r.exitCx && cz == r.exitCz) return Column.EXIT;
			}
			return Column.WALL;
		}
		return Column.FLOOR;
	}

	/** Four lights per cell (4 blocks apart, at offsets 2 and 6), like the dense grid of the original. */
	public Ceiling ceiling(int x, int z) {
		int part = roomPart(x, z);
		if (part == WhiteRoom.INTERIOR) return Ceiling.ROOM_LIGHT;
		if (part != WhiteRoom.NONE && part != WhiteRoom.DOOR) return Ceiling.TILE;
		if (inSealedCell(x, z)) return Ceiling.TILE;
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		if ((ox != 2 && ox != 6) || (oz != 2 && oz != 6)) return Ceiling.TILE;
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		Region r = region(rx, rz);
		int cx = (x - rx * REGION) / CELL, cz = (z - rz * REGION) / CELL;
		// one light of the cell may be broken (the lamps in front of an exit are driven by FlickerDriver)
		if (r.light[cx][cz] == Ceiling.BROKEN_LIGHT && ox == 2 && oz == 6) return Ceiling.BROKEN_LIGHT;
		// ordinary lamps flicker on demand (FlickerDriver swaps one in for a moment)
		return Ceiling.LIGHT;
	}

	// ---------------------------------------------------------------- cell level queries (global cell coords)

	/** Directions: 0 = +x (east), 1 = -x (west), 2 = +z (south), 3 = -z (north). */
	public static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	/** Can you walk from cell (gx, gz) to its neighbour in direction {@code dir}? */
	public boolean passable(int gx, int gz, int dir) {
		return switch (dir) {
			case 0 -> verticalEdgeAt((gx + 1) * CELL, gz * CELL + CENTER).passable();
			case 1 -> verticalEdgeAt(gx * CELL, gz * CELL + CENTER).passable();
			case 2 -> horizontalEdgeAt(gx * CELL + CENTER, (gz + 1) * CELL).passable();
			default -> horizontalEdgeAt(gx * CELL + CENTER, gz * CELL).passable();
		};
	}

	/** A random safe standing position (cell centre) within {@code radiusRegions} regions of the origin. */
	public int[] randomSpawn(Random rnd, int radiusRegions) {
		int rx = rnd.nextInt(radiusRegions * 2 + 1) - radiusRegions;
		int rz = rnd.nextInt(radiusRegions * 2 + 1) - radiusRegions;
		int cx = rnd.nextInt(CELLS), cz = rnd.nextInt(CELLS);
		return new int[]{rx * REGION + cx * CELL + CENTER, rz * REGION + cz * CELL + CENTER};
	}
}
