package com.kskeskin.backrooms.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.ModItems;
import com.kskeskin.backrooms.block.WallDecalBlock;

/**
 * The first wake-up in Level 0: players wake up a few rooms apart, and spray painted arrows with
 * "STAY TOGETHER" under them lead every one of them to the same room, where a barrel holds one
 * hazmat suit per player (pieces scattered randomly in the barrel).
 */
public final class MeetingPoint {
	/** Where a player wakes up and which way they look (yaw). */
	public record Spot(Vec3 pos, float yaw) {
	}

	private static final int Y_TEXT = 3;
	private static final int Y_ARROW = 4;
	private static final int MAX_SEARCH = 14;

	private MeetingPoint() {
	}

	/** Picks the meeting room (a cell near the origin). Returns the barrel position. */
	public static BlockPos chooseBarrel(Random rnd) {
		// inside region (0, 0), the middle of the door-free 3x3 regions
		int gx = 1 + rnd.nextInt(6), gz = 1 + rnd.nextInt(6);
		return new BlockPos(gx * Level0Layout.CELL + Level0Layout.CENTER, Level0ChunkGenerator.FLOOR_Y + 1, gz * Level0Layout.CELL + Level0Layout.CENTER);
	}

	/**
	 * Prepares spawn spots for {@code players} players around the meeting room at {@code barrel},
	 * paints the arrows along their routes and puts their suits in the barrel.
	 */
	public static List<Spot> gather(ServerLevel level, Level0Layout layout, BlockPos barrel, int players, int newSuits, Random rnd) {
		int mx = Math.floorDiv(barrel.getX(), Level0Layout.CELL), mz = Math.floorDiv(barrel.getZ(), Level0Layout.CELL);

		// BFS over cells from the meeting room
		Map<Long, long[]> parent = new HashMap<>(); // cell -> {parent cell, distance}
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		parent.put(key(mx, mz), new long[]{Long.MIN_VALUE, 0});
		queue.add(new int[]{mx, mz});
		List<int[]> candidates = new ArrayList<>();
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			long dist = parent.get(key(c[0], c[1]))[1];
			if (dist >= 4 && dist <= 5) candidates.add(c); // everyone walks roughly the same distance
			if (dist >= 6) continue;
			for (int d = 0; d < 4; d++) {
				int nx = c[0] + Level0Layout.DIRS[d][0], nz = c[1] + Level0Layout.DIRS[d][1];
				if (Math.abs(nx - mx) > MAX_SEARCH || Math.abs(nz - mz) > MAX_SEARCH) continue;
				if (parent.containsKey(key(nx, nz)) || !layout.passable(c[0], c[1], d)) continue;
				parent.put(key(nx, nz), new long[]{key(c[0], c[1]), dist + 1});
				queue.add(new int[]{nx, nz});
			}
		}
		if (candidates.isEmpty()) {
			// tiny pocket around the meeting room: fall back to anything reachable
			for (Map.Entry<Long, long[]> e : parent.entrySet()) {
				if (e.getValue()[1] >= 2) candidates.add(new int[]{unkeyX(e.getKey()), unkeyZ(e.getKey())});
			}
		}
		if (candidates.isEmpty()) candidates.add(new int[]{mx, mz});
		Collections.shuffle(candidates, rnd);

		Map<Long, Direction> painted = new HashMap<>(); // cell -> face of the painted wall
		Set<Long> decided = new HashSet<>(); // cells already considered for a sign
		List<Spot> spawns = new ArrayList<>();
		for (int i = 0; i < players; i++) {
			int[] start = candidates.get(i % candidates.size());

			// walk the route to the meeting room and paint arrows in each room on the way
			long cur = key(start[0], start[1]);
			// signs: at the start, on every turn, right after every turn, and otherwise only every
			// other room along a straight stretch
			Direction incoming = null;
			boolean prevTurn = false;
			int sinceSign = 0;
			while (true) {
				long[] info = parent.get(cur);
				if (info == null || info[0] == Long.MIN_VALUE) break;
				long next = info[0];
				int cx = unkeyX(cur), cz = unkeyZ(cur), nx = unkeyX(next), nz = unkeyZ(next);
				Direction out = dir(nx - cx, nz - cz);
				boolean turn = incoming != null && incoming != out;
				boolean want = incoming == null || turn || prevTurn || sinceSign >= 1;
				if (painted.containsKey(cur)) {
					sinceSign = 0;
				} else if (want && decided.add(cur)) {
					Direction face = paintRoute(level, layout, cx, cz, incoming, out);
					if (face != null) {
						painted.put(cur, face);
						sinceSign = 0;
					} else {
						sinceSign++;
					}
				} else {
					sinceSign++;
				}
				prevTurn = turn;
				incoming = out;
				cur = next;
			}

			// wake up looking at the first painted wall (or along the route)
			long sk = key(start[0], start[1]);
			Direction look = painted.containsKey(sk) ? painted.get(sk).getOpposite() : routeDir(parent, sk);
			Vec3 pos = new Vec3(start[0] * Level0Layout.CELL + Level0Layout.CENTER + 0.5, Level0ChunkGenerator.FLOOR_Y + 1,
					start[1] * Level0Layout.CELL + Level0Layout.CENTER + 0.5);
			spawns.add(new Spot(pos, look == null ? 0 : look.toYRot()));
		}

		// the meeting room itself: "STAY TOGETHER" on every solid wall, and the supply barrel
		paintText(level, layout, mx, mz);
		fillBarrels(level, barrel, newSuits, rnd);
		return spawns;
	}

	private static Direction routeDir(Map<Long, long[]> parent, long cell) {
		long[] info = parent.get(cell);
		if (info == null || info[0] == Long.MIN_VALUE) return null;
		return dir(unkeyX(info[0]) - unkeyX(cell), unkeyZ(info[0]) - unkeyZ(cell));
	}

	private static Direction dir(int dx, int dz) {
		return dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	/**
	 * Paints arrows + text in room (gx, gz). On a turn the wall straight ahead of someone walking in is
	 * used (the arrow points into the turn); otherwise a side wall. Returns the painted face or null.
	 */
	private static Direction paintRoute(ServerLevel level, Level0Layout layout, int gx, int gz, Direction incoming, Direction out) {
		List<Direction> faces = new ArrayList<>();
		if (incoming != null && incoming != out) faces.add(incoming.getOpposite()); // wall in front, facing the walker
		if (out.getAxis() == Direction.Axis.X) {
			faces.add(Direction.SOUTH);
			faces.add(Direction.NORTH);
		} else {
			faces.add(Direction.EAST);
			faces.add(Direction.WEST);
		}
		for (Direction face : faces) {
			if (face.getAxis() == out.getAxis() && face != (incoming == null ? null : incoming.getOpposite())) continue;
			List<BlockPos> wall = wallPositions(layout, gx, gz, face);
			if (wall == null) continue;
			Direction right = face.getCounterClockWise();
			int arrow = right == out ? WallDecalBlock.ARROW_RIGHT : WallDecalBlock.ARROW_LEFT;
			for (int i = 0; i < 4; i++) {
				set(level, wall.get(i).atY(Y_TEXT), face, WallDecalBlock.TEXT_FIRST + i);
			}
			for (int i = 1; i < 3; i++) { // 2 arrows under the middle of the text
				set(level, wall.get(i).atY(Y_ARROW), face, arrow);
			}
			return face;
		}
		return null;
	}

	private static void paintText(ServerLevel level, Level0Layout layout, int gx, int gz) {
		for (Direction face : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST}) {
			List<BlockPos> wall = wallPositions(layout, gx, gz, face);
			if (wall == null) continue;
			for (int i = 0; i < 4; i++) {
				set(level, wall.get(i).atY(Y_TEXT), face, WallDecalBlock.TEXT_FIRST + i);
			}
		}
	}

	/**
	 * The wall of room (gx, gz) whose painted side faces {@code face} (into the room), as the 4 leftmost
	 * blocks seen by someone looking at it, ordered left to right; null if that wall is not solid there.
	 */
	private static List<BlockPos> wallPositions(Level0Layout layout, int gx, int gz, Direction face) {
		int c = Level0Layout.CELL;
		List<BlockPos> list = new ArrayList<>();
		for (int a = 1; a < c; a++) {
			int x, z;
			switch (face) {
				case SOUTH -> { x = gx * c + a; z = gz * c; }          // north wall, painted side faces south
				case NORTH -> { x = gx * c + a; z = (gz + 1) * c; }    // south wall
				case EAST -> { x = gx * c; z = gz * c + a; }           // west wall
				default -> { x = (gx + 1) * c; z = gz * c + a; }       // east wall, faces west
			}
			list.add(new BlockPos(x, 0, z));
		}
		Direction right = face.getCounterClockWise();
		list.sort((p, q) -> Integer.compare(
				p.getX() * right.getStepX() + p.getZ() * right.getStepZ(),
				q.getX() * right.getStepX() + q.getZ() * right.getStepZ()));
		int first = (list.size() - 4) / 2; // centre the 4 blocks on the wall
		List<BlockPos> four = list.subList(first, first + 4);
		for (BlockPos p : four) {
			if (layout.column(p.getX(), p.getZ()) != Level0Layout.Column.WALL) return null;
		}
		return new ArrayList<>(four);
	}

	private static void set(ServerLevel level, BlockPos pos, Direction face, int part) {
		BlockState state = ModBlocks.WALL_DECAL.defaultBlockState()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, face)
				.setValue(WallDecalBlock.PART, part);
		level.setBlockAndUpdate(pos, state);
	}

	/** One suit per player, pieces scattered over random slots; extra barrels next to it when full. */
	private static void fillBarrels(ServerLevel level, BlockPos barrel, int suits, Random rnd) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < suits; i++) items.addAll(ModItems.suit());
		if (!level.getBlockState(barrel).is(Blocks.BARREL)) {
			level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		}
		BlockPos[] spots = {barrel, barrel.east(), barrel.west(), barrel.north(), barrel.south()};
		int s = 0;
		while (!items.isEmpty() && s < spots.length) {
			BlockPos pos = spots[s++];
			if (!level.getBlockState(pos).is(Blocks.BARREL)) {
				level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
			}
			BlockEntity be = level.getBlockEntity(pos);
			if (!(be instanceof BarrelBlockEntity container)) continue;
			List<Integer> free = new ArrayList<>();
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				if (container.getItem(slot).isEmpty()) free.add(slot);
			}
			Collections.shuffle(free, rnd);
			for (int slot : free) {
				if (items.isEmpty()) break;
				container.setItem(slot, items.remove(items.size() - 1));
			}
			container.setChanged();
		}
	}

	/** Number of items in the barrel(s) at the meeting room (used by /backrooms debug). */
	public static int countItems(ServerLevel level, BlockPos barrel) {
		int n = 0;
		for (BlockPos pos : new BlockPos[]{barrel, barrel.east(), barrel.west(), barrel.north(), barrel.south()}) {
			if (level.getBlockEntity(pos) instanceof BarrelBlockEntity container) {
				for (int slot = 0; slot < container.getContainerSize(); slot++) n += container.getItem(slot).getCount();
			}
		}
		return n;
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	private static int unkeyX(long k) {
		return (int) (k >> 32);
	}

	private static int unkeyZ(long k) {
		return (int) k;
	}
}
