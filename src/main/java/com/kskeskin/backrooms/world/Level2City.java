package com.kskeskin.backrooms.world;

import java.util.HashMap;
import java.util.HashSet;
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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.MotionLightBlock;

/**
 * Level 2: the snowy city from {@link CitySchematic}, repeated endlessly in every direction. Walking off one edge
 * walks straight into the next copy (no teleport, no loading screen). World x/z = tile * size + schematic x/z,
 * world y = schematic y; below the city (y &lt; 0) is solid rock.
 * <p>
 * The exit is one ground floor flat, chosen per world from the seed, at the same spot in every copy:
 * <ul>
 *   <li>its front door is a fire door in the building's outside wall, two steps up from the street (the buildings of
 *       the map are closed: their entrances end in a wall);</li>
 *   <li>its windowless 2x2 bathroom is behind a second fire door: a spiral staircase in it goes down
 *       ({@link #STEPS} steps) into a small basement (3 wide, 4 long) under the building, with the bottom fire door
 *       in its end wall. None of it can be seen from outside.</li>
 * </ul>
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
	/** The basement floor block (you stand at BASEMENT_FLOOR + 1). */
	public static final int BASEMENT_FLOOR = 5 - STEPS;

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
			List<CitySchematic.Exit> all = city().exits;
			e = all.isEmpty() ? null : all.get(new Random(seed ^ 0x4C3256C17EL).nextInt(all.size()));
			exit = e;
		}
		return e;
	}

	/** World position (x, y, z) of schematic position (sx, y, sz) in the copy of the city that contains (x, z). */
	public static int[] near(int x, int z, int sx, int y, int sz) {
		int tx = Math.floorDiv(x, city().width), tz = Math.floorDiv(z, city().length);
		return new int[]{tx * city().width + sx, y, tz * city().length + sz};
	}

	/** Front door of the exit flat (lower half) in the copy that contains (x, z). */
	public int[] flatDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		return e == null ? null : near(x, z, e.x(), e.y(), e.z());
	}

	/** The bathroom (top) door of the stairwell, lower half. */
	public int[] topDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		return e == null ? null : near(x, z, e.roomX(), e.y(), e.roomZ());
	}

	/** The fire door at the bottom of the stairs, lower half. */
	public int[] bottomDoorNear(int x, int z) {
		CitySchematic.Exit e = exit();
		if (e == null) return null;
		return near(x, z, e.roomX() - 4 * e.roomIntoX(), BASEMENT_FLOOR + 1, e.roomZ() - 4 * e.roomIntoZ());
	}

	/** Is the block position inside the exit flat (any copy)? */
	public boolean inExitApartment(int x, int y, int z) {
		CitySchematic.Exit e = exit();
		return e != null && y >= e.y() && y <= e.y() + 2 && e.contains(localX(x), localZ(z));
	}

	/** Past the bathroom door: in the bathroom, on the stairs or in the basement (any copy). */
	public boolean inStairwell(int x, int y, int z) {
		if (exit() == null) return false;
		overrides();
		long k = CitySchematic.key(localX(x), localZ(z));
		if (roomCells.contains(k)) return y >= BASEMENT_FLOOR && y <= exit().y() + 1;
		return basementCells.contains(k) && y > BASEMENT_FLOOR && y <= BASEMENT_FLOOR + 3;
	}

	/** Where the siren sounds from: the middle of the exit flat (schematic coordinates). */
	public double[] sirenSource() {
		CitySchematic.Exit e = exit();
		if (e == null) return null;
		double sx = 0, sz = 0;
		for (long k : e.cells()) {
			sx += (int) (k >> 32);
			sz += (int) k;
		}
		return new double[]{sx / e.cells().size() + 0.5, e.y() + 1.5, sz / e.cells().size() + 0.5};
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
		int y0 = e.y();          // you stand at y0 on the ground floor; its floor block is y0 - 1
		int top = y0 - 2;        // highest block under the floor that we may rebuild

		// front door of the flat and the bathroom door: fire doors
		put(map, e.x(), y0, e.z(), fireDoor(e.intoX(), e.intoZ(), e.hingeRight(), true));
		put(map, e.x(), y0 + 1, e.z(), fireDoor(e.intoX(), e.intoZ(), e.hingeRight(), false));
		// two steps up from the street to the door in the outside wall
		BlockState step = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dir(e.intoX(), e.intoZ()));
		put(map, e.x() - e.intoX(), y0 - 1, e.z() - e.intoZ(), step);
		put(map, e.x() - e.intoX(), y0 - 2, e.z() - e.intoZ(), Blocks.POLISHED_ANDESITE.defaultBlockState());
		put(map, e.x() - 2 * e.intoX(), y0 - 2, e.z() - 2 * e.intoZ(), step);
		put(map, e.roomX(), y0, e.roomZ(), fireDoor(e.roomIntoX(), e.roomIntoZ(), e.roomHingeRight(), true));
		put(map, e.roomX(), y0 + 1, e.roomZ(), fireDoor(e.roomIntoX(), e.roomIntoZ(), e.roomHingeRight(), false));

		int ix = e.roomIntoX(), iz = e.roomIntoZ(), sx = e.sideX(), sz = e.sideZ();
		int dx = e.roomX(), dz = e.roomZ();
		// the 2x2 bathroom, walked round in this order going down: R1, R2, R2+side, R1+side
		int[][] cyc = {{dx + ix, dz + iz}, {dx + 2 * ix, dz + 2 * iz}, {dx + 2 * ix + sx, dz + 2 * iz + sz}, {dx + ix + sx, dz + iz + sz}};
		// basement: 3 wide, 4 long, from under the bathroom door back under the flat
		int[][] base = new int[12][];
		int n = 0;
		for (int t = 0; t < 4; t++) {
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
		// 2. the bathroom is emptied (fittings gone); its floor stays only where nothing goes through it
		for (int[] c : cyc) {
			room.add(CitySchematic.key(c[0], c[1]));
			put(map, c[0], y0, c[1], air);
			put(map, c[0], y0 + 1, c[1], air);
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
			boolean lampHere = i % 3 == 1 && (i / 3 == 0 || i / 3 == 2);
			put(map, c[0], BASEMENT_FLOOR + 4, c[1], lampHere ? lamp : ceiling);
		}
		// 5. the way on: a fire door in the end wall (locked until everyone is down and the top door has shut)
		int bx = dx - 4 * ix, bz = dz - 4 * iz;
		put(map, bx, BASEMENT_FLOOR + 1, bz, fireDoor(-ix, -iz, false, true));
		put(map, bx, BASEMENT_FLOOR + 2, bz, fireDoor(-ix, -iz, false, false));
		roomCells = room;
		basementCells = basement;
		return map;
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
