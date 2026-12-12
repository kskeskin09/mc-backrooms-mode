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
 * Level 1's exit: a windowless steel fire door with a push bar. Unbreakable; locked until Level 2 exists
 * (the white room behind it is already there).
 */
public class FireDoorBlock extends DoorBlock {
	public FireDoorBlock(Properties properties) {
		super(BlockSetType.IRON, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!level.isClientSide() && level.getServer() != null) {
			SilentCommands.run(level.getServer(), "title " + player.getStringUUID()
					+ " actionbar {\"translate\":\"block.backrooms.exit_door.locked\"}");
			SilentCommands.run(level.getServer(), "playsound minecraft:block.iron_door.close block " + player.getStringUUID()
					+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.5 1.4");
		}
		return InteractionResult.SUCCESS;
	}
}
