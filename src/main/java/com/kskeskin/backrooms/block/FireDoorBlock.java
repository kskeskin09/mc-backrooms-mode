package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.event.SilentCommands;
import com.kskeskin.backrooms.event.Stairwell;
import com.kskeskin.backrooms.event.Level2;

/**
 * The windowless steel fire door with a push bar (exits of Level 1, 2 and 3). Unbreakable, and it can never be closed
 * by hand: a door the game put there as a way out stays open once opened (ordinary doors, like Level 2's dark oak
 * entrance doors, open and close freely).
 * <ul>
 *   <li>The door into the stairwell opens; once everyone is inside it shuts by itself and stays locked.</li>
 *   <li>The door at the bottom of the stairs stays locked until then; after that it opens (and stays open).</li>
 * </ul>
 */
public class FireDoorBlock extends DoorBlock {
	public FireDoorBlock(Properties properties) {
		super(BlockSetType.IRON, properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide() || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
		boolean canOpen = server.dimension() == Backrooms.LEVEL_1 ? Stairwell.canOpen(server, lower)
				: server.dimension() == Backrooms.LEVEL_2 ? Level2.canOpen(server, lower)
				: server.dimension() == Backrooms.LEVEL_3 ? com.kskeskin.backrooms.event.Level3.canOpen(server, lower)
				: server.dimension() == Backrooms.LEVEL_4 ? com.kskeskin.backrooms.event.Level4.canOpen(server, lower)
				: server.dimension() == Backrooms.LEVEL_5 && com.kskeskin.backrooms.event.Level5.canOpen(server, lower);
		if (canOpen) {
			if (!isOpen(state)) {
				setOpen(player, level, state, pos, true);
				// the first door of the way out: whoever opens it first chooses this exit for everyone
				boolean first = server.dimension() == Backrooms.LEVEL_1 ? Stairwell.isTopDoor(lower)
						: server.dimension() == Backrooms.LEVEL_2 ? Level2.isTopDoor(lower)
						: server.dimension() == Backrooms.LEVEL_4 ? com.kskeskin.backrooms.event.Level4.isTopDoor(lower)
						: server.dimension() == Backrooms.LEVEL_5 ? com.kskeskin.backrooms.event.Level5.isTopDoor(lower)
						: com.kskeskin.backrooms.event.Level3.isTopDoor(lower);
				if (first && player instanceof net.minecraft.server.level.ServerPlayer sp) Backrooms.claimExit(server.getServer(), server, lower, sp);
			}
		} else {
			// Level 4's STAFF doors are nothing to do with us: no note there (Kerem)
			boolean staff = server.dimension() == Backrooms.LEVEL_4 && state.is(com.kskeskin.backrooms.ModBlocks.STAFF_DOOR);
			// Level 5: the red door the group came through is just shut behind them (no note)
			if (server.dimension() == Backrooms.LEVEL_5 && state.is(com.kskeskin.backrooms.ModBlocks.FIRE_DOOR)) staff = true;
			if (!staff && player instanceof net.minecraft.server.level.ServerPlayer sp) com.kskeskin.backrooms.event.Notices.translated(sp, "block.backrooms.exit_door.locked");
			SilentCommands.run(server.getServer(), "playsound minecraft:block.iron_door.close block " + player.getStringUUID()
					+ " " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0.5 1.4");
		}
		return InteractionResult.SUCCESS;
	}
}
