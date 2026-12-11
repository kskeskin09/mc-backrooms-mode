package com.kskeskin.backrooms.event;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import com.kskeskin.backrooms.block.FlickeringLightBlock;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.Level0Layout;
import com.kskeskin.backrooms.world.LayoutHolder;

/**
 * Flickering lamps act up when someone is near: roughly 3 times a minute for a normal flickering
 * lamp and 7 times a minute for the lamp in front of an exit door (random, never on a fixed beat).
 */
final class FlickerDriver {
	private static final int RADIUS = 16;
	private static final double NORMAL_PER_SECOND = 3.0 / 60.0;
	private static final double NERVOUS_PER_SECOND = 7.0 / 60.0;

	private FlickerDriver() {
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_0);
		if (level == null) return;
		Level0Layout layout = LayoutHolder.get();
		Set<BlockPos> lamps = new HashSet<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel0(p)) continue;
			int px = p.getBlockX(), pz = p.getBlockZ();
			for (int x = px - RADIUS; x <= px + RADIUS; x++) {
				for (int z = pz - RADIUS; z <= pz + RADIUS; z++) {
					Level0Layout.Ceiling c = layout.ceiling(x, z);
					if (c == Level0Layout.Ceiling.FLICKERING_LIGHT || c == Level0Layout.Ceiling.NERVOUS_LIGHT) {
						lamps.add(new BlockPos(x, Level0ChunkGenerator.CEILING_Y, z));
					}
				}
			}
		}
		for (BlockPos pos : lamps) {
			if (!level.isLoaded(pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof FlickeringLightBlock lamp)) continue;
			double chance = lamp.isNervous() ? NERVOUS_PER_SECOND : NORMAL_PER_SECOND;
			if (level.getRandom().nextDouble() < chance) lamp.startFlicker(state, level, pos, level.getRandom());
		}
	}
}
