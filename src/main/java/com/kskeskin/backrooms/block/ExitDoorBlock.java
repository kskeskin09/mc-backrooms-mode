package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The exit door of Level 0: looks like a plain dark oak door and is unbreakable like everything else.
 * It opens into the white room and then stays open for good (it can't be closed again).
 */
public class ExitDoorBlock extends DoorBlock {
	public ExitDoorBlock(Properties properties) {
		super(BlockSetType.DARK_OAK, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!isOpen(state)) setOpen(player, level, state, pos, true);
		return InteractionResult.SUCCESS;
	}
}
