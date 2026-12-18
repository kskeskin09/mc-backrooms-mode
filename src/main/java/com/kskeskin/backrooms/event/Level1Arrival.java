package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Arriving in Level 1 (Kerem 2026-12-18): no white room any more. Players wake up right in the garage, in front of a
 * door-sized patch of Level 0 wallpaper in a parking back wall (solid: there is no way back through it).
 */
public final class Level1Arrival {
	private Level1Arrival() {
	}

	private static BlockPos patch() {
		int[] a = LayoutHolder.level1().arrivalDoor();
		return new BlockPos(a[0], Level1Layout.FLOOR_Y + 1, a[1]);
	}

	/** Does this world have the wallpaper patch (or, made before 0.15.5, the dark oak door of the old white room)? */
	public static boolean built(ServerLevel level1) {
		var st = level1.getBlockState(patch());
		return st.is(ModBlocks.WALLPAPER) || st.is(ModBlocks.EXIT_DOOR);
	}

	/** Where the players coming into Level 1 wake up, from the {@code first}th on (old worlds: along a parking wall). */
	public static List<Level1Layout.Spot> spots(MinecraftServer server, int first, int count) {
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		Level1Layout layout = LayoutHolder.level1();
		List<Level1Layout.Spot> all = level1 != null && built(level1)
				? layout.arrivalOutsideSpots(first + count) : layout.arrival(first + count);
		return new ArrayList<>(all.subList(Math.min(first, all.size()), all.size()));
	}
}
