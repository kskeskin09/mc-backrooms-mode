package com.kskeskin.backrooms.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Level 2: the snowy city from {@link CitySchematic}, repeated endlessly in every direction. Walking off one edge
 * walks straight into the next copy (no teleport, no loading screen). World x/z = tile * size + schematic x/z,
 * world y = schematic y.
 * <p>
 * The exit is one apartment door, chosen per world from the seed. It is at the same spot in every copy.
 */
public final class Level2City {
	/** Exits are only picked on the first floors (y of the floor you stand on), so they can be found in ~10-15 min. */
	public static final int MAX_EXIT_Y = 14;
	/** Arrival point: on the main road between the two northern apartment blocks, facing south. */
	public static final int SPAWN_X = 240;
	public static final int SPAWN_Y = 4;
	public static final int SPAWN_Z = 151;
	public static final float SPAWN_YAW = 0.0F;

	private final long seed;
	private volatile CitySchematic.Exit exit;

	public Level2City(long seed) {
		this.seed = seed;
	}

	public long seed() {
		return seed;
	}

	public static CitySchematic city() {
		return CitySchematic.get();
	}

	public static int localX(int x) {
		return Math.floorMod(x, city().width);
	}

	public static int localZ(int z) {
		return Math.floorMod(z, city().length);
	}

	/** The apartment door that leads out of Level 2 in this world (schematic coordinates). */
	public CitySchematic.Exit exit() {
		CitySchematic.Exit e = exit;
		if (e == null) {
			List<CitySchematic.Exit> low = new ArrayList<>();
			for (CitySchematic.Exit c : city().exits) if (c.y() <= MAX_EXIT_Y) low.add(c);
			if (low.isEmpty()) low = city().exits;
			e = low.isEmpty() ? null : low.get(new Random(seed ^ 0x4C3256C17EL).nextInt(low.size()));
			exit = e;
		}
		return e;
	}

	/** Is this world column the exit door (lower half at y) of some copy of the city? */
	public boolean isExitDoor(int x, int z) {
		CitySchematic.Exit e = exit();
		return e != null && localX(x) == e.x() && localZ(z) == e.z();
	}

	/** World position of the exit door (lower half) in the copy of the city that contains (x, z). */
	public int[] exitDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		if (e == null) return null;
		int tx = Math.floorDiv(x, city().width), tz = Math.floorDiv(z, city().length);
		return new int[]{tx * city().width + e.x(), e.y(), tz * city().length + e.z()};
	}

	/** Is the block position inside the exit apartment (any copy)? */
	public boolean inExitApartment(int x, int y, int z) {
		CitySchematic.Exit e = exit();
		return e != null && y >= e.y() && y <= e.y() + 2 && e.contains(localX(x), localZ(z));
	}

	public record Spot(int x, int y, int z, float yaw) {
	}

	/** Where the {@code i}-th arriving player appears: side by side along the road. */
	public static Spot arrival(int i) {
		int dx = (i % 8) * 2;
		int dz = (i / 8) * 2;
		return new Spot(SPAWN_X + dx, SPAWN_Y, SPAWN_Z + dz, SPAWN_YAW);
	}
}
