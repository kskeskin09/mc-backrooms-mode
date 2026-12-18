package com.kskeskin.backrooms.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.MotionLightBlock;

/**
 * Level 2: the snowy city from {@link CitySchematic}, repeated endlessly in every direction. Walking off one edge
 * walks straight into the next copy (no teleport, no loading screen). World x/z = tile * size + schematic x/z,
 * world y = schematic y; below the city (y &lt; 0) is solid rock.
 * <p>
 * The exit is behind one of the dark oak entrance doors (chosen per world from the seed, at the same spot in every
 * copy). The entrances of this map are closed: the dark oak door opens into a one block deep vestibule that ends in a
 * wall. At the exit, that wall has a fire door; behind it a walled-in spiral staircase goes down ({@link #STEPS}
 * steps) into a 3x3 basement under the vestibule, with the bottom fire door in its end wall. None of it can be seen
 * from outside. Whatever the city had where the exit is built goes (half doors included), so nothing is in the way.
 */
public final class Level2City {
	/** Arrival point (Kerem's choice): in the lane between the two rows of garages, facing north. */
	public static final int SPAWN_X = 212;
	public static final int SPAWN_Y = 4;
	public static final int SPAWN_Z = 394;
	public static final float SPAWN_YAW = 180.0F;
	/** The STAY TOGETHER barrel right in front of the arrival spots (only in the first copy of the city). */
	public static final int BARREL_X = 216;
	public static final int BARREL_Z = 391;

	/** Steps of the spiral staircase (4 per turn); it ends on the basement floor. */
	public static final int STEPS = 9;
	/** You stand at this height in the street, the vestibules and the doorway of the top fire door. */
	public static final int EXIT_Y = 5;
	/** The basement floor block (you stand at BASEMENT_FLOOR + 1). */
	public static final int BASEMENT_FLOOR = EXIT_Y - 1 - STEPS;

	private final long seed;
	private volatile CitySchematic.Exit exit;
	private volatile Map<Long, Map<Integer, BlockState>> overrides;
	private volatile Set<Long> roomCells;
	private volatile Set<Long> basementCells;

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

	/** The flat that leads out of Level 2 in this world (schematic coordinates). */
	public CitySchematic.Exit exit() {
		CitySchematic.Exit e = exit;
		if (e == null) {
			// never within the 80x80 square around the arrival (Kerem), in any copy of the city
			List<CitySchematic.Exit> all = new ArrayList<>();
			for (CitySchematic.Exit c : city().exits) if (!nearArrival(c)) all.add(c);
			// nor in the nearest apartment building (Kerem 2026-12-18)
			List<CitySchematic.Exit> far = new ArrayList<>(all);
			far.removeAll(nearestBuilding(all));
			if (!far.isEmpty()) all = far;
			if (all.isEmpty()) all = city().exits;
			e = all.isEmpty() ? null : all.get(new Random(seed ^ 0x4C3256C17EL).nextInt(all.size()));
			exit = e;
		}
		return e;
	}

	private static double arrivalDistance(CitySchematic.Exit e) {
		int dx = Math.abs(e.x() - SPAWN_X), dz = Math.abs(e.z() - SPAWN_Z);
		dx = Math.min(dx, city().width - dx);
		dz = Math.min(dz, city().length - dz);
		return Math.sqrt((double) dx * dx + (double) dz * dz);
	}

	/**
	 * The entrances of the apartment building nearest to the arrival: the nearest entrance and every entrance chained to
	 * it along the same front (same x or z within a block, at most 40 blocks to the next one).
	 */
	private static List<CitySchematic.Exit> nearestBuilding(List<CitySchematic.Exit> from) {
		List<CitySchematic.Exit> building = new ArrayList<>();
		CitySchematic.Exit first = null;
		for (CitySchematic.Exit c : from) if (first == null || arrivalDistance(c) < arrivalDistance(first)) first = c;
		if (first == null) return building;
		building.add(first);
		for (int i = 0; i < building.size(); i++) {
			CitySchematic.Exit b = building.get(i);
			for (CitySchematic.Exit c : from) {
				if (building.contains(c)) continue;
				boolean sameZ = Math.abs(c.z() - b.z()) <= 1 && Math.abs(c.x() - b.x()) <= 40;
				boolean sameX = Math.abs(c.x() - b.x()) <= 1 && Math.abs(c.z() - b.z()) <= 40;
				if (sameZ || sameX) building.add(c);
			}
		}
		return building;
	}

	/** Half the side of the square around the arrival where the exit may not be (Kerem: 80x80). */
	public static final int NO_EXIT_RADIUS = 40;

	private static boolean nearArrival(CitySchematic.Exit e) {
		int dx = Math.abs(e.x() - SPAWN_X), dz = Math.abs(e.z() - SPAWN_Z);
		dx = Math.min(dx, city().width - dx);
		dz = Math.min(dz, city().length - dz);
		return dx <= NO_EXIT_RADIUS && dz <= NO_EXIT_RADIUS;
	}

	/** World position (x, y, z) of schematic position (sx, y, sz) in the copy of the city that contains (x, z). */
	public static int[] near(int x, int z, int sx, int y, int sz) {
		int tx = Math.floorDiv(x, city().width), tz = Math.floorDiv(z, city().length);
		return new int[]{tx * city().width + sx, y, tz * city().length + sz};
	}

	/** The dark oak door in front of the exit (lower half) in the copy that contains (x, z). */
	public int[] entranceNear(int x, int z) {
		CitySchematic.Exit e = exit();
		return e == null ? null : near(x, z, e.x(), e.y(), e.z());
	}

	/** The top fire door of the stairwell (in the wall of the vestibule), lower half. */
	public int[] topDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		return e == null ? null : near(x, z, e.roomX(), e.y(), e.roomZ());
	}

	/** The fire door at the bottom of the stairs, lower half. */
	public int[] bottomDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		if (e == null) return null;
		return near(x, z, e.roomX() - 3 * e.roomIntoX(), BASEMENT_FLOOR + 1, e.roomZ() - 3 * e.roomIntoZ());
	}

	/** Past the top fire door: on the stairs or in the basement (any copy). */
	public boolean inStairwell(int x, int y, int z) {
		if (exit() == null) return false;
		overrides();
		long k = CitySchematic.key(localX(x), localZ(z));
		if (roomCells.contains(k)) return y >= BASEMENT_FLOOR && y <= exit().y() + 1;
		return basementCells.contains(k) && y > BASEMENT_FLOOR && y <= BASEMENT_FLOOR + 3;
	}

	/** Where the siren sounds from: the top of the spiral staircase, just behind the fire door (schematic coordinates). */
	public double[] sirenSource() {
		CitySchematic.Exit e = exit();
		if (e == null) return null;
		return new double[]{e.roomX() + 0.5 + 1.5 * e.roomIntoX() + 0.5 * e.sideX(), EXIT_Y + 1.5,
				e.roomZ() + 0.5 + 1.5 * e.roomIntoZ() + 0.5 * e.sideZ()};
	}

	/** Blocks that replace the city's own at this schematic column (y -> state), or null. */
	public Map<Integer, BlockState> overrides(int sx, int sz) {
		return overrides().get(CitySchematic.key(sx, sz));
	}

	private Map<Long, Map<Integer, BlockState>> overrides() {
		Map<Long, Map<Integer, BlockState>> o = overrides;
		if (o == null) {
			synchronized (this) {
				o = overrides;
				if (o == null) o = overrides = build();
			}
		}
		return o;
	}

	private static Direction dir(int dx, int dz) {
		return dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static BlockState fireDoor(int intoX, int intoZ, boolean hingeRight, boolean lower) {
		return ModBlocks.FIRE_DOOR.defaultBlockState()
				.setValue(DoorBlock.FACING, dir(intoX, intoZ))
				.setValue(DoorBlock.HINGE, hingeRight ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT)
				.setValue(DoorBlock.HALF, lower ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
	}

	private Map<Long, Map<Integer, BlockState>> build() {
		Map<Long, Map<Integer, BlockState>> map = new HashMap<>();
		Set<Long> room = new HashSet<>();
		Set<Long> basement = new HashSet<>();
		CitySchematic.Exit e = exit();
		if (e == null) {
			roomCells = room;
			basementCells = basement;
			return map;
		}
		BlockState wall = ModBlocks.GARAGE_WALL.defaultBlockState();
		BlockState floor = ModBlocks.GARAGE_FLOOR.defaultBlockState();
		BlockState ceiling = ModBlocks.GARAGE_CEILING.defaultBlockState();
		BlockState lamp = ModBlocks.MOTION_LIGHT.defaultBlockState().setValue(MotionLightBlock.LIT, true);
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState light = Blocks.LIGHT.defaultBlockState();
		int y0 = EXIT_Y;         // you stand at y0 in the vestibule; its floor block is y0 - 1
		int top = y0 - 2;        // highest block under the floor that we may rebuild

		// the top fire door, in the wall at the back of the vestibule
		put(map, e.roomX(), y0, e.roomZ(), fireDoor(e.roomIntoX(), e.roomIntoZ(), e.roomHingeRight(), true));
		put(map, e.roomX(), y0 + 1, e.roomZ(), fireDoor(e.roomIntoX(), e.roomIntoZ(), e.roomHingeRight(), false));

		int ix = e.roomIntoX(), iz = e.roomIntoZ(), sx = e.sideX(), sz = e.sideZ();
		int dx = e.roomX(), dz = e.roomZ();
		// the 2x2 stairwell behind the door, walked round in this order going down: R1, R2, R2+side, R1+side
		int[][] cyc = {{dx + ix, dz + iz}, {dx + 2 * ix, dz + 2 * iz}, {dx + 2 * ix + sx, dz + 2 * iz + sz}, {dx + ix + sx, dz + iz + sz}};
		// basement: 3x3, from under the fire door back under the vestibule
		int[][] base = new int[9][];
		int n = 0;
		for (int t = 0; t < 3; t++) {
			for (int l = -1; l <= 1; l++) base[n++] = new int[]{dx - t * ix + l * sx, dz - t * iz + l * sz};
		}
		// 1. a solid box of concrete around everything below the floor (one block thicker than the stairwell)
		Set<Long> cols = new HashSet<>();
		for (int[] c : cyc) cols.add(CitySchematic.key(c[0], c[1]));
		for (int[] c : base) cols.add(CitySchematic.key(c[0], c[1]));
		Set<Long> box = new HashSet<>(cols);
		for (long k : cols) {
			int cx = (int) (k >> 32), cz = (int) k;
			for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) box.add(CitySchematic.key(cx + ox, cz + oz));
		}
		CitySchematic city = city();
		for (long k : box) {
			int cx = (int) (k >> 32), cz = (int) k;
			// near the surface only under the building's floor, so nothing shows outside
			boolean underFloor = cx >= 0 && cz >= 0 && cx < city.width && cz < city.length && !city.isAir(cx, y0 - 1, cz);
			for (int y = BASEMENT_FLOOR - 1; y <= top; y++) {
				if (y >= 1 && !underFloor) continue;
				put(map, cx, y, cz, wall);
			}
		}
		// 2. the top of the stairwell: emptied, walled in (inside the building, whatever was there) and roofed
		for (int[] c : cyc) {
			room.add(CitySchematic.key(c[0], c[1]));
			put(map, c[0], y0, c[1], air);
			put(map, c[0], y0 + 1, c[1], air);
			put(map, c[0], y0 + 2, c[1], ceiling);
		}
		for (int d = 1; d <= 3; d++) {
			for (int o = -1; o <= 2; o++) {
				if (d <= 2 && o >= 0 && o <= 1) continue;
				int cx = dx + d * ix + o * sx, cz = dz + d * iz + o * sz;
				for (int y = y0 - 1; y <= y0 + 2; y++) put(map, cx, y, cz, wall);
			}
		}
		// 3. the spiral: step k (1..STEPS) has its stair block at y0 - 1 - k and 3 blocks of headroom
		for (int k = 1; k <= STEPS; k++) {
			int[] c = cyc[(k - 1) % 4];
			int s = y0 - 1 - k;
			for (int y = s + 1; y <= s + 3; y++) put(map, c[0], y, c[1], air);
		}
		for (int k = 1; k <= STEPS; k++) {
			int[] c = cyc[(k - 1) % 4];
			int[] prev = k == 1 ? new int[]{dx, dz} : cyc[(k - 2) % 4];
			int s = y0 - 1 - k;
			put(map, c[0], s, c[1], ModBlocks.GARAGE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, dir(prev[0] - c[0], prev[1] - c[1])));
			if (k % 2 == 1 && k > 2) put(map, c[0], s + 3, c[1], light);
		}
		// 4. the basement: floor, 3 blocks of air, ceiling with two lamps
		for (int i = 0; i < base.length; i++) {
			int[] c = base[i];
			basement.add(CitySchematic.key(c[0], c[1]));
			put(map, c[0], BASEMENT_FLOOR, c[1], floor);
			for (int y = BASEMENT_FLOOR + 1; y <= BASEMENT_FLOOR + 3; y++) put(map, c[0], y, c[1], air);
			boolean lampHere = i == 4;
			put(map, c[0], BASEMENT_FLOOR + 4, c[1], lampHere ? lamp : ceiling);
		}
		// 5. the way on: a fire door in the end wall (locked until everyone is down and the top door has shut)
		int bx = dx - 3 * ix, bz = dz - 3 * iz;
		put(map, bx, BASEMENT_FLOOR + 1, bz, fireDoor(-ix, -iz, false, true));
		put(map, bx, BASEMENT_FLOOR + 2, bz, fireDoor(-ix, -iz, false, false));
		clearPartners(map);
		roomCells = room;
		basementCells = basement;
		return map;
	}

	/**
	 * Half of a door (or of a tall plant, a bed ...) of the city whose other half was replaced would break as soon as
	 * something next to it updates, and drop an item: the other half goes too.
	 */
	private static void clearPartners(Map<Long, Map<Integer, BlockState>> map) {
		CitySchematic city = city();
		BlockState air = Blocks.AIR.defaultBlockState();
		List<int[]> extra = new java.util.ArrayList<>();
		for (Map.Entry<Long, Map<Integer, BlockState>> col : map.entrySet()) {
			int x = (int) (col.getKey() >> 32), z = (int) (long) col.getKey();
			if (x < 0 || z < 0 || x >= city.width || z >= city.length) continue;
			for (Map.Entry<Integer, BlockState> e : col.getValue().entrySet()) {
				int y = e.getKey();
				if (y < 0 || y >= city.height) continue;
				BlockState old = city.get(x, y, z);
				if (old.equals(e.getValue())) continue;
				if (old.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
					int py = old.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? y + 1 : y - 1;
					extra.add(new int[]{x, py, z});
				}
				if (old.hasProperty(BlockStateProperties.BED_PART)) {
					Direction f = old.getValue(BlockStateProperties.HORIZONTAL_FACING);
					if (old.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) f = f.getOpposite();
					extra.add(new int[]{x + f.getStepX(), y, z + f.getStepZ()});
				}
			}
		}
		for (int[] p : extra) {
			Map<Integer, BlockState> col = map.get(CitySchematic.key(p[0], p[2]));
			if (col == null || !col.containsKey(p[1])) put(map, p[0], p[1], p[2], air);
		}
	}

	private static void put(Map<Long, Map<Integer, BlockState>> map, int x, int y, int z, BlockState state) {
		map.computeIfAbsent(CitySchematic.key(x, z), k -> new HashMap<>()).put(y, state);
	}

	public record Spot(int x, int y, int z, float yaw) {
	}

	/** Where the {@code i}-th arriving player appears: side by side across the lane, 5 to a row. */
	public static Spot arrival(int i) {
		int dx = (i % 5) * 2;
		int dz = (i / 5) * 2;
		return new Spot(SPAWN_X + dx, SPAWN_Y, SPAWN_Z + dz, SPAWN_YAW);
	}
}
