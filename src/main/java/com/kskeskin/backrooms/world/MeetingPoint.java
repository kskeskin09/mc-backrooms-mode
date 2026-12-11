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
	private static final int Y_TEXT = 3;
	private static final int Y_ARROW = 4;
	private static final int MAX_SEARCH = 14;

	private MeetingPoint() {
	}

	/** Picks the meeting room (a cell near the origin). Returns the barrel position. */
	public static BlockPos chooseBarrel(Random rnd) {
		int gx = rnd.nextInt(9) - 4, gz = rnd.nextInt(9) - 4;
		return new BlockPos(gx * Level0Layout.CELL + Level0Layout.CENTER, Level0ChunkGenerator.FLOOR_Y + 1, gz * Level0Layout.CELL + Level0Layout.CENTER);
	}

	/**
	 * Prepares spawn spots for {@code players} players around the meeting room at {@code barrel},
	 * paints the arrows along their routes and puts their suits in the barrel.
	 */
	public static List<Vec3> gather(ServerLevel level, Level0Layout layout, BlockPos barrel, int players, Random rnd) {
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
			if (dist >= 3 && dist <= 6) candidates.add(c);
			if (dist >= 7) continue;
			for (int d = 0; d < 4; d++) {
				int nx = c[0] + Level0Layout.DIRS[d][0], nz = c[1] + Level0Layout.DIRS[d][1];
				if (Math.abs(nx - mx) > MAX_SEARCH || Math.abs(nz - mz) > MAX_SEARCH) continue;
				if (parent.containsKey(key(nx, nz)) || !layout.passable(c[0], c[1], d)) continue;
				parent.put(key(nx, nz), new long[]{key(c[0], c[1]), dist + 1});
				queue.add(new int[]{nx, nz});
			}
		}
		if (candidates.isEmpty()) candidates.add(new int[]{mx, mz});
		Collections.shuffle(candidates, rnd);

		Set<Long> painted = new HashSet<>();
		List<Vec3> spawns = new ArrayList<>();
		for (int i = 0; i < players; i++) {
			int[] start = candidates.get(i % candidates.size());
			spawns.add(new Vec3(start[0] * Level0Layout.CELL + Level0Layout.CENTER + 0.5, Level0ChunkGenerator.FLOOR_Y + 1, start[1] * Level0Layout.CELL + Level0Layout.CENTER + 0.5));

			// walk the route to the meeting room and paint arrows in each room on the way
			long cur = key(start[0], start[1]);
			while (true) {
				long[] info = parent.get(cur);
				if (info == null || info[0] == Long.MIN_VALUE) break;
				long next = info[0];
				int cx = unkeyX(cur), cz = unkeyZ(cur), nx = unkeyX(next), nz = unkeyZ(next);
				if (painted.add(cur)) paintRoute(level, layout, cx, cz, nx - cx, nz - cz);
				cur = next;
			}
		}

		// the meeting room itself: "STAY TOGETHER" on a wall, and the supply barrel
		paintText(level, layout, mx, mz);
		fillBarrels(level, barrel, players, rnd);
		return spawns;
	}

	private static void paintRoute(ServerLevel level, Level0Layout layout, int gx, int gz, int dx, int dz) {
		Direction travel = dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
		// the two side walls of the room, relative to the direction of travel
		Direction[] faces = travel.getAxis() == Direction.Axis.X
				? new Direction[]{Direction.SOUTH, Direction.NORTH}
				: new Direction[]{Direction.EAST, Direction.WEST};
		for (Direction face : faces) {
			List<BlockPos> wall = wallPositions(layout, gx, gz, face);
			if (wall == null) continue;
			Direction right = face.getCounterClockWise();
			int arrow = right == travel ? WallDecalBlock.ARROW_RIGHT : WallDecalBlock.ARROW_LEFT;
			for (int i = 0; i < 4; i++) {
				set(level, wall.get(i).atY(Y_TEXT), face, WallDecalBlock.TEXT_FIRST + i);
			}
			set(level, wall.get(1).atY(Y_ARROW), face, arrow);
			set(level, wall.get(2).atY(Y_ARROW), face, arrow);
			return;
		}
	}

	private static void paintText(ServerLevel level, Level0Layout layout, int gx, int gz) {
		for (Direction face : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST}) {
			List<BlockPos> wall = wallPositions(layout, gx, gz, face);
			if (wall == null) continue;
			for (int i = 0; i < 4; i++) {
				set(level, wall.get(i).atY(Y_TEXT), face, WallDecalBlock.TEXT_FIRST + i);
			}
			return;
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
	private static void fillBarrels(ServerLevel level, BlockPos barrel, int players, Random rnd) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < players; i++) items.addAll(ModItems.suit());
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
