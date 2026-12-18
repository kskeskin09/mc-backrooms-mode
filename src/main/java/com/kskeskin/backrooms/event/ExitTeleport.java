package com.kskeskin.backrooms.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level0Layout;
import com.kskeskin.backrooms.world.Level1Layout;
import com.kskeskin.backrooms.world.Level2City;
import com.kskeskin.backrooms.world.Level3Layout;
import com.kskeskin.backrooms.world.Level4Layout;
import com.kskeskin.backrooms.world.Level5Layout;

/** Find the nearest outer door from the layout without loading all intervening chunks. */
final class ExitTeleport {
	private ExitTeleport() {}

	static boolean teleport(ServerPlayer player) {
		var level = player.level();
		if (Backrooms.isInLevel0(player)) {
			// Level 0's exit is a walk-through wall, not a door: stand right in front of it, facing it
			int[] d = LevelTransition.nearestExit(player.getBlockX(), player.getBlockZ());
			if (d == null) return false;
			Vec3 front = new Vec3(d[0] + 0.5 - 1.5 * d[2], 2, d[1] + 0.5 - 1.5 * d[3]);
			float yaw = (float) Math.toDegrees(Math.atan2(-d[2], d[3]));
			if (player.teleport(new TeleportTransition(level, front, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING)) == null) return false;
			player.resetFallDistance();
			return true;
		}
		BlockPos door = nearest(player);
		if (door == null) return false;
		var state = level.getBlockState(door);
		if (!(state.getBlock() instanceof DoorBlock)) return false;
		var into = state.getValue(DoorBlock.FACING);
		BlockPos front = door.relative(into.getOpposite());
		if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()
				|| !level.getBlockState(front.above()).getCollisionShape(level, front.above()).isEmpty()
				|| level.getBlockState(front.below()).getCollisionShape(level, front.below()).isEmpty()) return false;
		float yaw = (float) Math.toDegrees(Math.atan2(-into.getStepX(), into.getStepZ()));
		if (player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(front), Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING)) == null) return false;
		player.resetFallDistance();
		return true;
	}

	private static BlockPos nearest(ServerPlayer player) {
		int x = player.getBlockX(), z = player.getBlockZ();
		if (player.level().dimension() == Backrooms.LEVEL_6) return Pools.door(Pools.exit(player.level()));
		if (Backrooms.isInLevel0(player)) return regionDoor(x, z, true);
		if (Backrooms.isInLevel1(player)) return regionDoor(x, z, false);
		if (Backrooms.isInLevel2(player)) {
			var e = LayoutHolder.level2().exit();
			if (e == null) return null;
			var city = Level2City.city();
			// Round to the nearest copy, including across a tile boundary.
			int dx = Math.floorDiv(x - e.roomX() + city.width / 2, city.width);
			int dz = Math.floorDiv(z - e.roomZ() + city.length / 2, city.length);
			return new BlockPos(e.roomX() + dx * city.width, e.y(), e.roomZ() + dz * city.length);
		}
		if (Backrooms.isInLevel3(player)) {
			var e = LayoutHolder.level3().nearestExit(x, z, 26);
			return e == null ? null : new BlockPos(e.x(), Level3Layout.FLOOR_Y + 1, e.z());
		}
		if (Backrooms.isInLevel4(player)) {
			int hall = Math.floorDiv(z, Level4Layout.HALL_SPACING);
			BlockPos best = null;
			for (int i = hall - 5; i <= hall + 5; i++) {
				var e = LayoutHolder.level4().exit(i);
				if (e != null) best = closer(x, z, best, new BlockPos(e.x(), Level4Layout.HALL_FLOOR_Y + 1, e.z()));
			}
			return best;
		}
		if (Backrooms.isInLevel5(player)) {
			var e = LayoutHolder.level5().nearestExit(x, z, 16);
			return e == null ? null : new BlockPos(e.x(), Level5Layout.LEDGE_WALK_Y, e.z());
		}
		return null;
	}

	private static BlockPos regionDoor(int x, int z, boolean yellowRooms) {
		int width = yellowRooms ? Level0Layout.REGION : Level1Layout.SUPER;
		int depth = yellowRooms ? Level0Layout.REGION : Level1Layout.ROW * Level1Layout.ROWS_PER_REGION;
		BlockPos best = null;
		// Expand by one ring until even the closest unsearched region is farther away.
		for (int r = 0; r <= 12; r++) {
			for (int i = -r; i <= r; i++) {
				for (int j = -r; j <= r; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
					int px = x + i * width, pz = z + j * depth;
					if (yellowRooms) {
						int[] d = LayoutHolder.get().exitDoor(px, pz);
						if (d != null) best = closer(x, z, best, new BlockPos(d[0], 2, d[1]));
					} else {
						var region = LayoutHolder.level1().regionAt(px, pz);
						if (region.hasDoor()) best = closer(x, z, best, new BlockPos(region.doorX, Level1Layout.FLOOR_Y + 1, region.doorZ));
					}
				}
			}
			long bound = r * Math.min(width, depth);
			if (best != null && distanceSquared(x, z, best) <= bound * bound) break;
		}
		return best;
	}

	private static BlockPos closer(int x, int z, BlockPos best, BlockPos candidate) {
		return best == null || distanceSquared(x, z, candidate) < distanceSquared(x, z, best) ? candidate : best;
	}

	private static long distanceSquared(int x, int z, BlockPos door) {
		long dx = door.getX() - x, dz = door.getZ() - z;
		return dx * dx + dz * dz;
	}
}
