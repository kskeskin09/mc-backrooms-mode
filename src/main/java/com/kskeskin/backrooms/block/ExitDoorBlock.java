package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

import com.kskeskin.backrooms.event.SilentCommands;

/**
 * The old dark oak exit door of Level 0 (and of Level 1's arrival room). Since 0.15.5 (Kerem 2026-12-18) Level 0's exit
 * is a walk-through wall and Level 1 has no arrival room, so this block is only left in worlds made before; it stays
 * shut ("The door is locked.").
 */
public class ExitDoorBlock extends DoorBlock {
	public ExitDoorBlock(Properties properties) {
		super(BlockSetType.DARK_OAK, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide() || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.kskeskin.backrooms.event.Notices.translated(sp, "block.backrooms.exit_door.locked");
		SilentCommands.run(server.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
				+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.6 1.6");
		return InteractionResult.SUCCESS;
	}
}
