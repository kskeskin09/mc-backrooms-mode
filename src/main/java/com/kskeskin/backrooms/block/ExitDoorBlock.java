package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.event.SilentCommands;

/**
 * The exit door of Level 0: looks like a plain dark oak door and is unbreakable like everything else.
 * It opens into the white room and then stays open for good (it can't be closed again). Once somebody has
 * stepped into one white room, the other exit doors of the level stay shut: everyone leaves through that one.
 */
public class ExitDoorBlock extends DoorBlock {
	public ExitDoorBlock(Properties properties) {
		super(BlockSetType.DARK_OAK, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide() || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		if (server.dimension() == Backrooms.LEVEL_1) {
			// the door out of Level 1's arrival room: opens freely until everyone is out, then it is locked
			if (com.kskeskin.backrooms.event.LevelTransition.isLocked(server, lower)) {
				if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.kskeskin.backrooms.event.Notices.translated(sp, "block.backrooms.exit_door.locked");
				SilentCommands.run(server.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
						+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.6 1.6");
			} else if (!isOpen(state)) {
				setOpen(player, level, state, pos, true);
			}
			return InteractionResult.SUCCESS;
		}
		if (com.kskeskin.backrooms.event.LevelTransition.isLocked(server, lower)) {
			// everyone went through: shut and locked behind them
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.kskeskin.backrooms.event.Notices.translated(sp, "block.backrooms.exit_door.locked");
			SilentCommands.run(server.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
					+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.6 1.6");
		} else if (Backrooms.isExitAllowed(server, lower)) {
			if (!isOpen(state)) {
				setOpen(player, level, state, pos, true);
				// whoever opens an exit door first chooses it for everyone
				if (player instanceof net.minecraft.server.level.ServerPlayer sp) Backrooms.claimExit(server.getServer(), server, lower, sp);
			}
		} else {
			// somebody already found another exit: everyone leaves together through that one
			if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.kskeskin.backrooms.event.Notices.translated(sp, "backrooms.exit_elsewhere");
			SilentCommands.run(server.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
					+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.6 1.6");
		}
		return InteractionResult.SUCCESS;
	}
}
