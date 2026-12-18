package com.kskeskin.backrooms.world;

import java.util.Random;

/** Both pool dimensions share the exact same plan. Y is absolute, v runs away from the deck. */
public final class PoolLayout {
	public static final int WIDTH = 40, LENGTH = 80, DEPTH = 48, LANE = 3, DECK = 6;
	public static final int FLOOR = DEPTH + 1, FEET = FLOOR + 1, HEIGHT = ((FEET + 20) / 16) * 16;
	/** Kerem: air height of the pool hall, the changing rooms and the cabins (cabins are open at the top). */
	public static final int HALL_H = 5, ROOM_H = 4, CABIN_H = 3;
	/** Highest block above FLOOR that is ever filled (the hall ceiling). */
	public static final int TOP = HALL_H + 1;

	public enum Cell {
		AIR, TILE, MOSAIC, LINE, DRAIN, GRATE, WATER, WHITE, LIGHT, GLASS,
		NORTH_DOOR, SOUTH_DOOR, NORTH_SINK, SOUTH_SINK, STAIN, DARK, NORTH_MIRROR, SOUTH_MIRROR,
		/** Just the tile face of a wall (facing the room), so the mirrored room shows behind it through the glass. */
		NORTH_SKIN, SOUTH_SKIN,
		/** The mirrored sink right behind a real one, with the wall face on its back (facing the room). */
		NORTH_SINK_BACK, SOUTH_SINK_BACK
	}

	/**
	 * Kerem (2026-12-18): the washroom mirrors reflect for real. The glass is the face of the back wall (v = MIRROR_V)
	 * towards the room; behind it, rows MIRROR_V .. TWIN_END hold the changing room mirrored at that plane (row v shows
	 * row 2 * MIRROR_V - 1 - v), sealed and never reachable. Players and figures are drawn in it by the client.
	 */
	public static final int MIRROR_V = 10, TWIN_END = 2 * MIRROR_V - 1;
	/** The glass: 4 wide over the sinks, 2 high (Kerem). */
	public static final int MIRROR_U0 = 15, MIRROR_U1 = 18, MIRROR_H0 = 2, MIRROR_H1 = 3;

	/** z of the mirror plane on the far (true) or near side. */
	public static double mirrorPlaneZ(boolean far) {
		return far ? LENGTH + DECK + MIRROR_V : -DECK - MIRROR_V;
	}

	/** Row v (from the deck, as in plan) of block z, or -1 on the deck / in the hall. */
	public static int row(int z) {
		int dz = Math.max(-z, z - LENGTH + 1);
		return dz <= DECK ? -1 : dz - DECK - 1;
	}

	/** Is block z in the mirrored copy behind a washroom mirror? */
	public static boolean isTwin(int z) {
		int v = row(z);
		return v >= MIRROR_V && v <= TWIN_END;
	}

	/** The block z mirrored at the washroom mirror plane of its side (for blocks of a changing room or its copy). */
	public static int mirrorZ(int z) {
		return z >= LENGTH ? 2 * (LENGTH + DECK + MIRROR_V) - 1 - z : -2 * (DECK + MIRROR_V) - 1 - z;
	}

	private PoolLayout() {}

	public record Cabin(int x, int z, int step) {
		public int doorZ() { return z + 2 * step; }
		public boolean inside(int px, int pz) {
			return Math.abs(px - x) <= 1 && (pz == z || pz == z + step);
		}
	}

	/** Nearest pair to the washroom first, alternating banks. */
	public static Cabin cabin(boolean far, int index) {
		int u = 10 - 4 * ((index % 6) / 2);
		int v = index % 2 == 0 ? 1 : 9;
		int dir = far ? 1 : -1;
		return new Cabin(index < 6 ? u - 1 : WIDTH - u, (far ? LENGTH - 1 : 0) + dir * (DECK + 1 + v),
				dir * (v == 1 ? 1 : -1));
	}

	public static int exit(long seed) {
		return new Random(seed ^ 0x79b2da17L).nextInt(12);
	}

	public static Cell cell(int x, int y, int z, boolean red) {
		Cell c = plan(x, y, z);
		if (!red || (c != Cell.TILE && c != Cell.MOSAIC && c != Cell.WHITE)) return c;
		// the mirrored room has the same stains as the real one
		int hz = isTwin(z) ? mirrorZ(z) : z;
		int hash = x * 73471 ^ hz * 39133 ^ y * 11939;
		hash = (hash ^ hash >>> 13) * 0x45d9f3b;
		int roll = (hash ^ hash >>> 16) & 15;
		if (roll < (c == Cell.WHITE ? 2 : 6)) return roll < 2 ? Cell.DARK : Cell.STAIN;
		return c;
	}

	private static Cell plan(int x, int y, int z) {
		int h = y - FLOOR;
		if (x < -DECK-1 || x > WIDTH+DECK || h > TOP || y < 0) return Cell.AIR;
		int dx = Math.max(-x, x-WIDTH+1), dz = Math.max(-z, z-LENGTH+1);
		int edge = Math.max(dx, dz);
		if (h < 0) {
			if (h < -DEPTH || edge > 1) return Cell.AIR;
			if (h == -DEPTH) {
				if (x % 8 == 4 && z % 10 == 5) return Cell.DRAIN;
				return x >= 0 && x % (LANE+1) == 1 ? Cell.LINE : Cell.MOSAIC;
			}
			if (edge <= 0) return Cell.WATER;
			if ((-h)%6 == 2 && (dx == 1 ? z : x)%8 == 4) return Cell.DRAIN;
			return Cell.MOSAIC;
		}
		if (dz <= DECK) {
			if (h == 0) return edge <= 0 ? Cell.WATER : edge == 1 ? Cell.GRATE : Cell.TILE;
			if (dx > DECK) return Cell.TILE;
			if (h == HALL_H + 1) {
				int fromX = Math.min(x+DECK, WIDTH+DECK-1-x);
				int fromZ = Math.min(z+DECK, LENGTH+DECK-1-z);
				return fromX%3 == 1 && fromZ%3 == 1 ? Cell.LIGHT : Cell.WHITE;
			}
			return Cell.AIR;
		}
		boolean far = z >= LENGTH;
		int u = Math.min(x+1, WIDTH-x), v = dz-DECK-1;
		if (v > TWIN_END) return Cell.AIR;
		if (v >= MIRROR_V) return twin(u, v, h, far);
		return room(u, v, h, far);
	}

	/** Row v >= MIRROR_V: the mirror wall (glass, wall faces) and the mirrored room behind it. */
	private static Cell twin(int u, int v, int h, boolean far) {
		Cell c = room(u, TWIN_END - v, h, far);
		if (v == MIRROR_V && u >= 0 && h >= 1 && h <= ROOM_H) {
			// a mirror over the sinks, in the back wall
			if (u >= MIRROR_U0 && u <= MIRROR_U1 && h >= MIRROR_H0 && h <= MIRROR_H1) return far ? Cell.NORTH_MIRROR : Cell.SOUTH_MIRROR;
			if (c == Cell.AIR) return far ? Cell.NORTH_SKIN : Cell.SOUTH_SKIN;
			if (c == Cell.NORTH_SINK || c == Cell.SOUTH_SINK) return far ? Cell.NORTH_SINK_BACK : Cell.SOUTH_SINK_BACK;
		}
		return switch (c) {
			case NORTH_DOOR -> Cell.SOUTH_DOOR;
			case SOUTH_DOOR -> Cell.NORTH_DOOR;
			case NORTH_SINK -> Cell.SOUTH_SINK;
			case SOUTH_SINK -> Cell.NORTH_SINK;
			default -> c;
		};
	}

	/** The changing room itself, rows 0..MIRROR_V - 1. */
	private static Cell room(int u, int v, int h, boolean far) {
		if (u < 0) return v == 0 ? Cell.TILE : Cell.AIR;
		if (h == 0) return Cell.TILE;
		if (h > ROOM_H + 1) return v == 0 ? Cell.TILE : Cell.AIR;
		if (h == ROOM_H + 1) return v == 0 ? Cell.TILE : u%3 == 2 && v%3 == 2 ? Cell.LIGHT : Cell.WHITE;
		// Kerem: one column of window, 2 high, at the end of the corridor
		if (u == 0 && v == 5 && (h == 2 || h == 3)) return Cell.GLASS;
		if (v == 0 && u == 18 && h <= 2) return far ? Cell.NORTH_DOOR : Cell.SOUTH_DOOR;
		// Kerem: a small 3-wide opening in the middle wall where the two rooms' pool doors meet
		if (u == 20 && v >= 1 && v <= 3 && h <= 3) return Cell.AIR;
		if (u == 0 || u == 20 || v == 0) return Cell.TILE;
		if (u == 13) return v >= 4 && v <= 6 ? Cell.AIR : Cell.TILE;
		if (u > 13) {
			if (v == 9 && h == 1 && u >= MIRROR_U0 && u <= MIRROR_U1) return far ? Cell.NORTH_SINK : Cell.SOUTH_SINK;
			return Cell.AIR;
		}
		if (v >= 4 && v <= 6) return Cell.AIR;
		// the cabins stay 3 high, open above
		if (h > CABIN_H) return Cell.AIR;
		if (v == 3 || v == 7) {
			if (u%4 == 2 && h <= 2) return (v == 3) == far ? Cell.NORTH_DOOR : Cell.SOUTH_DOOR;
			return Cell.TILE;
		}
		return u%4 == 0 ? Cell.TILE : Cell.AIR;
	}
}
