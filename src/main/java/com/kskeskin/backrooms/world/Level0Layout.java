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
 * The infinite floor is cut into <b>regions</b> of 8x8 <b>cells</b>; a cell is 6 blocks wide
 * (5 blocks of floor plus a 1 block wall line it shares with its neighbour), so a region is 48x48
 * blocks = exactly 3x3 chunks. Every region is generated on its own from (world seed, region x, region z),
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
 *   <li>Wall line crossings become pillars; open halls also get free-standing pillars.</li>
 *   <li>Every cell has a fluorescent light in the middle of the ceiling (some are broken/dark).</li>
 *   <li>About one region in nine hides an <b>exit door</b> in one of its walls.</li>
 * </ol>
 * Because each region is internally connected and every region border has 2+ openings, the whole
 * infinite level is a single connected graph with loops: from any spot there are always several
 * different paths to every exit.
 */
public final class Level0Layout {
	public static final int CELL = 6;
	public static final int CELLS = 8;
	public static final int REGION = CELL * CELLS; // 48 blocks = 3 chunks

	public enum Zone { MAZE, ROOMS, HALL }

	/** State of a wall segment between two cells. */
	public enum Edge {
		WALL, OPEN, DOOR;

		public boolean passable() {
			return this != WALL;
		}
	}

	public enum Column { FLOOR, WALL, DOORWAY, EXIT }

	public enum Ceiling { TILE, LIGHT, BROKEN_LIGHT }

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
		if (roll < 40) return Zone.MAZE;
		if (roll < 75) return Zone.ROOMS;
		return Zone.HALL;
	}

	private Region generate(int rx, int rz) {
		Random rnd = new Random(hash(rx, rz, 1));
		Zone zone = zoneFor(rx, rz);
		Region r = new Region(zone);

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
			int a = e[1] * CELLS + e[2];
			int b = e[0] == 0 ? (e[1] - 1) * CELLS + e[2] : e[1] * CELLS + (e[2] - 1);
			int ra = find(parent, a), rb = find(parent, b);
			if (ra != rb) {
				parent[ra] = rb;
				inTree[i] = true;
			}
		}

		double doorChance = switch (zone) {
			case MAZE -> 0.25;
			case ROOMS -> 0.75;
			case HALL -> 0.1;
		};
		double braid = switch (zone) {
			case MAZE -> 0.12;
			case ROOMS -> 0.22;
			case HALL -> 0.88;
		};

		for (int i = 0; i < edges.size(); i++) {
			int[] e = edges.get(i);
			Edge state;
			if (inTree[i] || rnd.nextDouble() < braid) {
				state = rnd.nextDouble() < doorChance ? Edge.DOOR : Edge.OPEN;
			} else {
				state = Edge.WALL;
			}
			set(r, e, state);
		}

		// 2) rooms: carve rectangles of cells (only ever removes walls -> connectivity preserved)
		int rooms = switch (zone) {
			case MAZE -> rnd.nextInt(2);
			case ROOMS -> 3 + rnd.nextInt(3);
			case HALL -> 1;
		};
		for (int i = 0; i < rooms; i++) {
			int w = 2 + rnd.nextInt(3), d = 2 + rnd.nextInt(3);
			int x0 = rnd.nextInt(CELLS - w + 1), z0 = rnd.nextInt(CELLS - d + 1);
			for (int cx = x0; cx < x0 + w; cx++) {
				for (int cz = z0; cz < z0 + d; cz++) {
					if (cx > x0) r.v[cx][cz] = Edge.OPEN;
					if (cz > z0) r.h[cx][cz] = Edge.OPEN;
				}
			}
		}

		// 3) borders: west (v[0][*]) and north (h[*][0]) are owned by this region.
		openBorder(rnd, r.v, true, zone);
		openBorder(rnd, r.h, false, zone);

		// 4) free standing pillars and lights
		double pillar = switch (zone) {
			case MAZE -> 0.15;
			case ROOMS -> 0.2;
			case HALL -> 0.55;
		};
		for (int a = 0; a < CELLS; a++) {
			for (int b = 0; b < CELLS; b++) {
				r.freePillar[a][b] = rnd.nextDouble() < pillar;
				double l = rnd.nextDouble();
				r.light[a][b] = l < 0.84 ? Ceiling.LIGHT : l < 0.95 ? Ceiling.BROKEN_LIGHT : Ceiling.TILE;
			}
		}

		// 5) exit door in roughly one region of nine (never in the spawn region)
		if (Math.floorMod(hash(rx, rz, 99), 9) == 0 && !(rx == 0 && rz == 0)) {
			for (int tries = 0; tries < 40; tries++) {
				boolean vertical = rnd.nextBoolean();
				int a = 1 + rnd.nextInt(CELLS - 1), b = rnd.nextInt(CELLS);
				int cx = vertical ? a : b, cz = vertical ? b : a;
				Edge e = vertical ? r.v[cx][cz] : r.h[cx][cz];
				if (e == Edge.WALL) {
					r.exitCx = cx;
					r.exitCz = cz;
					r.exitVertical = vertical;
					break;
				}
			}
		}
		return r;
	}

	private static void openBorder(Random rnd, Edge[][] arr, boolean vertical, Zone zone) {
		double extra = zone == Zone.HALL ? 0.75 : zone == Zone.ROOMS ? 0.2 : 0.12;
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

	/** What occupies the column at world (x, z) between floor and ceiling. */
	public Column column(int x, int z) {
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		if (ox == 0 && oz == 0) {
			// node where wall lines cross: solid if any adjoining wall stands, else maybe a free pillar
			// (doorways keep wall blocks next to the node, so only fully open edges leave it free)
			boolean wall = verticalEdgeAt(x, z + 1) != Edge.OPEN || verticalEdgeAt(x, z - 1) != Edge.OPEN
					|| horizontalEdgeAt(x + 1, z) != Edge.OPEN || horizontalEdgeAt(x - 1, z) != Edge.OPEN;
			if (wall) return Column.WALL;
			int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
			Region r = region(rx, rz);
			return r.freePillar[(x - rx * REGION) / CELL][(z - rz * REGION) / CELL] ? Column.WALL : Column.FLOOR;
		}
		if (ox == 0 || oz == 0) {
			boolean vertical = ox == 0;
			Edge e = vertical ? verticalEdgeAt(x, z) : horizontalEdgeAt(x, z);
			int along = vertical ? oz : ox; // 1..5
			if (e == Edge.OPEN) return Column.FLOOR;
			if (e == Edge.DOOR) return (along == 2 || along == 3) ? Column.DOORWAY : Column.WALL;
			// solid wall: maybe the exit door of this region
			int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
			Region r = region(rx, rz);
			if (r.exitCx >= 0 && r.exitVertical == vertical && along == 3) {
				int cx = (x - rx * REGION) / CELL, cz = (z - rz * REGION) / CELL;
				if (cx == r.exitCx && cz == r.exitCz) return Column.EXIT;
			}
			return Column.WALL;
		}
		return Column.FLOOR;
	}

	public Ceiling ceiling(int x, int z) {
		int ox = Math.floorMod(x, CELL), oz = Math.floorMod(z, CELL);
		if (ox != 3 || oz != 3) return Ceiling.TILE;
		int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
		return region(rx, rz).light[(x - rx * REGION) / CELL][(z - rz * REGION) / CELL];
	}

	// ---------------------------------------------------------------- cell level queries (global cell coords)

	/** Directions: 0 = +x (east), 1 = -x (west), 2 = +z (south), 3 = -z (north). */
	public static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	/** Can you walk from cell (gx, gz) to its neighbour in direction {@code dir}? */
	public boolean passable(int gx, int gz, int dir) {
		return switch (dir) {
			case 0 -> verticalEdgeAt((gx + 1) * CELL, gz * CELL + 3).passable();
			case 1 -> verticalEdgeAt(gx * CELL, gz * CELL + 3).passable();
			case 2 -> horizontalEdgeAt(gx * CELL + 3, (gz + 1) * CELL).passable();
			default -> horizontalEdgeAt(gx * CELL + 3, gz * CELL).passable();
		};
	}

	/** A random safe standing position (cell centre) within {@code radiusRegions} regions of the origin. */
	public int[] randomSpawn(Random rnd, int radiusRegions) {
		int rx = rnd.nextInt(radiusRegions * 2 + 1) - radiusRegions;
		int rz = rnd.nextInt(radiusRegions * 2 + 1) - radiusRegions;
		int cx = rnd.nextInt(CELLS), cz = rnd.nextInt(CELLS);
		return new int[]{rx * REGION + cx * CELL + 3, rz * REGION + cz * CELL + 3};
	}
}
