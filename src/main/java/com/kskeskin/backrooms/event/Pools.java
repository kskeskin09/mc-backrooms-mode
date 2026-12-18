package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.net.WakeUpPayload;
import com.kskeskin.backrooms.world.PoolLayout;
import com.kskeskin.backrooms.world.PoolLayout.Cabin;

/** Locker assignments and the shared exit of the two pool dimensions. */
public final class Pools {
	private static int fullTicks;
	private Pools() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Pools::tick);
		ServerTickEvents.END_SERVER_TICK.register(Pools::mirrorDoors);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> { fullTicks = 0; flowing = false; });
	}

	/** Lower halves of the real changing room doors (both ends, both rooms). */
	private static List<BlockPos> realDoors;

	private static List<BlockPos> realDoors() {
		if (realDoors == null) {
			List<BlockPos> out = new ArrayList<>();
			for (int x = -PoolLayout.DECK - 1; x <= PoolLayout.WIDTH + PoolLayout.DECK; x++) {
				for (int v = 0; v < PoolLayout.MIRROR_V; v++) {
					for (int z : new int[]{v + PoolLayout.LENGTH + PoolLayout.DECK, -v - PoolLayout.DECK - 1}) {
						var c = PoolLayout.cell(x, PoolLayout.FEET, z, false);
						if (c == PoolLayout.Cell.NORTH_DOOR || c == PoolLayout.Cell.SOUTH_DOOR) out.add(new BlockPos(x, PoolLayout.FEET, z));
					}
				}
			}
			realDoors = out;
		}
		return realDoors;
	}

	/** The doors in the mirrored rooms behind the washroom mirrors open and shut with the real ones. */
	private static void mirrorDoors(MinecraftServer server) {
		if ((server.getTickCount() & 1) != 0) return;
		for (var key : List.of(Backrooms.LEVEL_6, Backrooms.LEVEL_7)) {
			ServerLevel level = server.getLevel(key);
			if (level == null || level.players().isEmpty()) continue;
			for (BlockPos real : realDoors()) {
				BlockPos twin = new BlockPos(real.getX(), real.getY(), PoolLayout.mirrorZ(real.getZ()));
				if (!level.isLoaded(real) || !level.isLoaded(twin)) continue;
				BlockState r = level.getBlockState(real), t = level.getBlockState(twin);
				if (!(r.getBlock() instanceof DoorBlock) || !(t.getBlock() instanceof DoorBlock)) continue;
				boolean open = r.getValue(DoorBlock.OPEN);
				if (t.getValue(DoorBlock.OPEN) == open) continue;
				level.setBlock(twin, t.setValue(DoorBlock.OPEN, open), 18);
				BlockState upper = level.getBlockState(twin.above());
				if (upper.getBlock() instanceof DoorBlock) level.setBlock(twin.above(), upper.setValue(DoorBlock.OPEN, open), 18);
			}
		}
	}

	static Cabin exit(ServerLevel level) {
		return PoolLayout.cabin(true, PoolLayout.exit(level.getSeed()));
	}

	static BlockPos door(Cabin c) {
		return new BlockPos(c.x(), PoolLayout.FEET, c.doorZ());
	}

	private static int vacant(ServerLevel level, ServerPlayer player, int preferred) {
		boolean[] used = new boolean[12];
		for (ServerPlayer other : level.players()) {
			if (other == player || other.isSpectator()) continue;
			Integer slot = other.getAttached(ModAttachments.POOL_SLOT);
			if (slot != null && slot >= 0 && slot < 12) used[slot] = true;
		}
		if (preferred >= 0 && preferred < 6 && !used[preferred]) return preferred;
		for (int i = 0; i < used.length; i++) if (!used[i]) return i;
		return 6;
	}

	static boolean arrive(MinecraftServer server, ServerPlayer p, int number, int preferred) {
		ServerLevel target = server.getLevel(number == 6 ? Backrooms.LEVEL_6 : Backrooms.LEVEL_7);
		ServerLevel clean = server.getLevel(Backrooms.LEVEL_6);
		if (target == null || clean == null) return false;
		int slot = number == 6 ? vacant(target, p, preferred) : PoolLayout.exit(clean.getSeed());
		return move(p, target, number, slot);
	}

	static void respawn(ServerPlayer player, int number) {
		Integer slot = player.getAttached(ModAttachments.POOL_SLOT);
		var server = player.level().getServer();
		if (slot == null) arrive(server, player, number, -1);
		else move(player, server.getLevel(number == 6 ? Backrooms.LEVEL_6 : Backrooms.LEVEL_7), number, slot);
	}

	private static boolean move(ServerPlayer p, ServerLevel target, int number, int slot) {
		if (target == null) return false;
		Cabin c = PoolLayout.cabin(number == 7, slot);
		int n = number == 7 ? (int) target.players().stream().filter(q -> q != p && !q.isSpectator()).count() : 0;
		double x = c.x() + .5 + (n % 3 == 1 ? -.85 : n % 3 == 2 ? .85 : 0);
		Vec3 pos = new Vec3(x, PoolLayout.FEET, c.z() + .5 + (n / 3 % 2) * c.step());
		float yaw = c.step() > 0 ? 0 : 180;
		if (p.teleport(new TeleportTransition(target, pos, Vec3.ZERO, yaw, 0, TeleportTransition.DO_NOTHING)) == null) return false;
		Backrooms.bind(p);
		p.setAttached(ModAttachments.CURRENT_LEVEL, number);
		p.setAttached(ModAttachments.POOL_SLOT, slot);
		p.setAttached(ModAttachments.POOL_FLOW, 0.0F);
		p.setHealth(p.getMaxHealth());
		p.setAirSupply(p.getMaxAirSupply());
		p.clearFire();
		p.resetFallDistance();
		Backrooms.setRespawn(target.getServer(), p, target.dimension(), pos);
		ServerPlayNetworking.send(p, new WakeUpPayload());
		return true;
	}

	private static void close(ServerLevel level, Cabin c) {
		BlockPos pos = door(c);
		var state = level.getBlockState(pos);
		if (state.getBlock() instanceof DoorBlock block && state.getValue(DoorBlock.OPEN))
			block.setOpen(null, level, state, pos, false);
	}

	public static boolean closing(ServerLevel level, BlockPos pos) {
		if (fullTicks == 0 || level.dimension() != Backrooms.LEVEL_6) return false;
		BlockPos d = door(exit(level));
		return d.equals(pos) || d.above().equals(pos);
	}

	private static void broadcast(MinecraftServer server, float volume) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Float old = p.getAttached(ModAttachments.POOL_FLOW);
			if (old == null || old != volume) p.setAttached(ModAttachments.POOL_FLOW, volume);
		}
	}

	private static boolean flowing;

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(Backrooms.LEVEL_6);
		if (level == null || level.players().isEmpty()) {
			if (flowing) broadcast(server, 0);
			flowing = false;
			fullTicks = 0;
			return;
		}
		Cabin c = exit(level);
		List<ServerPlayer> group = new ArrayList<>();
		int inside = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.isSpectator() || !p.isAlive() || !Backrooms.isInBackrooms(p)) continue;
			group.add(p);
			if (p.level() == level && p.getBlockY() >= PoolLayout.FEET && p.getBlockY() < PoolLayout.FEET + 3
					&& c.inside(p.getBlockX(), p.getBlockZ())) inside++;
		}
		boolean full = inside > 0 && inside == group.size();
		float volume = inside == 0 ? 0 : .14F + .86F * inside / group.size();
		if (flowing || volume > 0) broadcast(server, volume);
		flowing = volume > 0;
		if (!full) {
			fullTicks = 0;
			return;
		}
		if (fullTicks++ == 0) close(level, c);
		if (fullTicks < 40) return;
		ServerLevel red = server.getLevel(Backrooms.LEVEL_7);
		if (red == null) { fullTicks = 0; return; }
		broadcast(server, 0);
		flowing = false;
		close(red, c);
		for (ServerPlayer p : group) arrive(server, p, 7, -1);
		fullTicks = 0;
	}

	static String report(MinecraftServer server, int number) {
		var level = server.getLevel(number == 6 ? Backrooms.LEVEL_6 : Backrooms.LEVEL_7);
		if (level == null) return "POOL_MISSING";
		int y = PoolLayout.FLOOR;
		boolean ok = level.getBlockState(new BlockPos(20, y, 40)).is(Blocks.WATER)
				&& level.getBlockState(new BlockPos(-1, y, 40)).is(ModBlocks.POOL_GRATE)
				&& level.getBlockState(new BlockPos(4, y-PoolLayout.DEPTH, 5)).is(ModBlocks.POOL_DRAIN)
				&& level.getBlockState(new BlockPos(1, y+PoolLayout.TOP, 1)).is(number == 6 ? ModBlocks.POOL_LAMP : ModBlocks.POOL_RED_LAMP);
		for (int i = 0; i < 12; i++) for (boolean far : new boolean[]{false,true}) {
			Cabin cabin = PoolLayout.cabin(far, i);
			ok &= level.getBlockState(door(cabin)).is(Blocks.BIRCH_DOOR)
					&& level.getBlockState(new BlockPos(cabin.x(), PoolLayout.FEET, cabin.z())).isAir();
		}
		// the real mirror: glass in the back wall, the mirrored sink and door behind it
		int mz = PoolLayout.LENGTH + PoolLayout.DECK + PoolLayout.MIRROR_V;
		ok &= level.getBlockState(new BlockPos(15, y + PoolLayout.MIRROR_H0, mz)).is(ModBlocks.MIRROR)
				&& level.getBlockState(new BlockPos(15, y + PoolLayout.MIRROR_H1, mz)).is(ModBlocks.MIRROR)
				&& level.getBlockState(new BlockPos(15, PoolLayout.FEET, mz)).is(ModBlocks.POOL_SINK)
				&& level.getBlockState(new BlockPos(15, PoolLayout.FEET, mz - 1)).is(ModBlocks.POOL_SINK)
				&& level.getBlockState(new BlockPos(13, PoolLayout.FEET, mz)).is(ModBlocks.POOL_TILE_SKIN)
				&& level.getBlockState(new BlockPos(17, PoolLayout.FEET, PoolLayout.mirrorZ(mz - PoolLayout.MIRROR_V))).is(Blocks.BIRCH_DOOR);
		return "L" + number + (ok ? "_POOL_OK" : "_POOL_BAD");
	}
}
