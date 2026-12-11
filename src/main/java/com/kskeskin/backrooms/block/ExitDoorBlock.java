package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A rare exit door hidden in the walls of Level 0. Later versions will lead to Level 1;
 * for now it is locked.
 */
public class ExitDoorBlock extends Block {
	public ExitDoorBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!level.isClientSide()) {
			player.displayClientMessage(Component.translatable("block.backrooms.exit_door.locked"), true);
		}
		return InteractionResult.SUCCESS;
	}
}
