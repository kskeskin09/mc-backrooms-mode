package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

import com.kskeskin.backrooms.event.SilentCommands;

/**
 * The exit door of Level 0: looks like a plain dark oak door, but is unbreakable like everything
 * else and stays locked until the next level exists.
 */
public class ExitDoorBlock extends DoorBlock {
	public ExitDoorBlock(Properties properties) {
		super(BlockSetType.DARK_OAK, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!level.isClientSide() && level.getServer() != null) {
			SilentCommands.run(level.getServer(), "title " + player.getStringUUID()
					+ " actionbar {\"translate\":\"block.backrooms.exit_door.locked\"}");
			SilentCommands.run(level.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
					+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.6 1.6");
		}
		return InteractionResult.SUCCESS;
	}
}
