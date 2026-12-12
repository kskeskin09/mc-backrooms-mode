package com.kskeskin.backrooms.world;

/**
 * The small all-white room behind an exit door (pure geometry, shared by every level).
 * <pre>
 *   into = 4   C S S S C      C = corner (plain level wall)
 *   into = 3   S . . . S      S = shell: a wall block with its inner face white
 *   into = 2   S . . . S      . = interior (white floor, glowing white ceiling)
 *   into = 1   S . . . S
 *   into = 0   w S D S w      D = the door, w = the ordinary wall the door is set in
 *              lat -2 ... +2
 * </pre>
 * {@code into} counts blocks from the door into the room, {@code lat} sideways.
 */
public final class WhiteRoom {
	public static final int NONE = -1;
	public static final int INTERIOR = 0;
	public static final int CORNER = 1;
	public static final int DOOR = 2;
	/** SHELL + f, where f is the direction the white face looks: 0 = north (-z), 1 = east (+x), 2 = south (+z), 3 = west (-x). */
	public static final int SHELL = 10;

	private WhiteRoom() {
	}

	/**
	 * @param dx, dz  door column
	 * @param ix, iz  unit vector from the door into the room
	 */
	public static int classify(int x, int z, int dx, int dz, int ix, int iz) {
		int into = (x - dx) * ix + (z - dz) * iz;
		int lat = ix != 0 ? z - dz : x - dx;
		if (into < 0 || into > 4 || lat < -2 || lat > 2) return NONE;
		if (into == 0) {
			if (lat == 0) return DOOR;
			return Math.abs(lat) == 1 ? SHELL + facing(ix, iz) : NONE;
		}
		if (into == 4) return Math.abs(lat) == 2 ? CORNER : SHELL + facing(-ix, -iz);
		if (Math.abs(lat) == 2) {
			int s = -Integer.signum(lat);
			return SHELL + (ix != 0 ? facing(0, s) : facing(s, 0));
		}
		return INTERIOR;
	}

	public static boolean isShell(int part) {
		return part >= SHELL;
	}

	/** Direction index 0..3 (N, E, S, W) of a horizontal unit vector. */
	public static int facing(int fx, int fz) {
		if (fz < 0) return 0;
		if (fx > 0) return 1;
		if (fz > 0) return 2;
		return 3;
	}
}
