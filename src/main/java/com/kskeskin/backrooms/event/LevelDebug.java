package com.kskeskin.backrooms.event;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level0Layout;
import com.kskeskin.backrooms.world.Level1Layout;

/** Checks of the generated levels for the CI smoke test (/backrooms debug check 0). */
final class LevelDebug {
	private LevelDebug() {
	}

	static String report(MinecraftServer server) {
		StringBuilder sb = new StringBuilder();
		ServerLevel l0 = server.getLevel(Backrooms.LEVEL_0);
		ServerLevel l1 = server.getLevel(Backrooms.LEVEL_1);
		if (l0 == null || l1 == null) return "LEVELS_MISSING";

		// Level 0: the nearest exit door and its white room
		Level0Layout layout0 = LayoutHolder.get();
		int[] door = null;
		search:
		for (int r = 2; r <= 6; r++) {
			for (int rx = -r; rx <= r; rx++) {
				for (int rz = -r; rz <= r; rz++) {
					door = layout0.exitDoor(rx * Level0Layout.REGION, rz * Level0Layout.REGION);
					if (door != null) break search;
				}
			}
		}
		if (door != null) {
			BlockPos d = new BlockPos(door[0], 2, door[1]);
			BlockPos inside = new BlockPos(door[0] + 2 * door[2], 1, door[1] + 2 * door[3]);
			BlockState doorState = l0.getBlockState(d);
			boolean ok = doorState.is(ModBlocks.EXIT_DOOR) && l0.getBlockState(inside).is(ModBlocks.WHITE_ROOM_FLOOR)
					&& l0.getBlockState(inside.above()).isAir() && l0.getBlockState(inside.atY(6)).is(ModBlocks.WHITE_ROOM_LIGHT)
					&& l0.getBlockState(inside.offset(2 * door[2], 2, 2 * door[3])).is(ModBlocks.WHITE_ROOM_SHELL);
			sb.append(ok ? "L0_ROOM_OK" : "L0_ROOM_BAD").append(" door=").append(d).append(' ').append(doorState).append("; ");
		} else {
			sb.append("L0_NO_DOOR; ");
		}

		// Level 1: arrival spots (free, wall behind), a light, a door
		Level1Layout layout1 = LayoutHolder.level1();
		List<Level1Layout.Spot> spots = layout1.arrival(3);
		boolean spotsOk = true;
		for (Level1Layout.Spot s : spots) {
			BlockPos p = new BlockPos(s.x(), Level1Layout.FLOOR_Y + 1, s.z());
			spotsOk &= l1.getBlockState(p).isAir() && l1.getBlockState(p.above()).isAir() && !l1.getBlockState(p.below()).isAir();
		}
		sb.append(spotsOk ? "L1_SPAWN_OK " : "L1_SPAWN_BAD ").append(spots).append("; ");
		Level1Layout.Spot s0 = spots.get(0);
		BlockState floor = l1.getBlockState(new BlockPos(s0.x(), Level1Layout.FLOOR_Y, s0.z()));
		sb.append(floor.is(ModBlocks.GARAGE_FLOOR) || floor.is(ModBlocks.GARAGE_LINE) ? "L1_FLOOR_OK; " : "L1_FLOOR_BAD " + floor + "; ");
		int lamps = 0;
		for (int x = s0.x() - 24; x <= s0.x() + 24; x++) {
			for (int z = s0.z() - 24; z <= s0.z() + 24; z++) {
				if (layout1.lamp(x, z) && l1.getBlockState(new BlockPos(x, Level1Layout.CEILING_Y, z)).is(ModBlocks.MOTION_LIGHT)) lamps++;
			}
		}
		sb.append(lamps > 0 ? "L1_LAMPS_OK " : "L1_LAMPS_BAD ").append(lamps).append("; ");
		// Level 1: the white arrival room behind the dark oak door, and the spots in front of the door
		int[] ad = layout1.arrivalDoor();
		boolean roomOk = l1.getBlockState(new BlockPos(ad[0], Level1Layout.FLOOR_Y + 1, ad[1])).is(ModBlocks.EXIT_DOOR)
				&& Level1Arrival.built(l1) && !Level1Arrival.locked(l1);
		for (Level1Layout.Spot s : layout1.arrivalRoomSpots(9)) {
			BlockPos p = new BlockPos(s.x(), Level1Layout.FLOOR_Y + 1, s.z());
			roomOk &= l1.getBlockState(p).isAir() && l1.getBlockState(p.above()).isAir() && l1.getBlockState(p.below()).is(ModBlocks.WHITE_ROOM_FLOOR)
					&& l1.getBlockState(p.atY(Level1Layout.CEILING_Y)).is(ModBlocks.WHITE_ROOM_LIGHT);
		}
		for (Level1Layout.Spot s : layout1.arrivalOutsideSpots(6)) {
			BlockPos p = new BlockPos(s.x(), Level1Layout.FLOOR_Y + 1, s.z());
			roomOk &= l1.getBlockState(p).isAir() && l1.getBlockState(p.above()).isAir() && !l1.getBlockState(p.below()).isAir();
		}
		sb.append(roomOk ? "L1_ARRIVAL_ROOM_OK " : "L1_ARRIVAL_ROOM_BAD ").append(java.util.Arrays.toString(ad)).append("; ");
		Level1Layout.Region r = layout1.region(2, 0);
		for (int s = -3; s <= 3 && !r.hasDoor(); s++) {
			for (int g = -3; g <= 3 && !r.hasDoor(); g++) r = layout1.region(s, g);
		}
		if (r.hasDoor()) {
			BlockPos d = new BlockPos(r.doorX, 2, r.doorZ);
			int[] b = Level1Layout.bottomDoor(r);
			BlockPos bottom = new BlockPos(b[0], b[1], b[2]);
			boolean ok = l1.getBlockState(d).is(ModBlocks.FIRE_DOOR)
					&& l1.getBlockState(new BlockPos(r.doorX + 2 * r.intoX, 1, r.doorZ + 2 * r.intoZ)).is(ModBlocks.GARAGE_FLOOR)
					&& l1.getBlockState(bottom).is(ModBlocks.FIRE_DOOR)
					&& l1.getBlockState(new BlockPos(r.doorX + 6 * r.intoX - r.intoZ, Level1Layout.FLOOR_Y + 3, r.doorZ + 6 * r.intoZ + r.intoX)).is(ModBlocks.GARAGE_STAIRS)
					&& !Stairwell.canOpen(l1, bottom) && Stairwell.canOpen(l1, d);
			sb.append(ok ? "L1_STAIRWELL_OK " : "L1_STAIRWELL_BAD ").append(d).append(" bottom=").append(bottom);
		} else {
			sb.append("L1_DOOR_NONE");
		}
		return sb.toString();
	}
}
