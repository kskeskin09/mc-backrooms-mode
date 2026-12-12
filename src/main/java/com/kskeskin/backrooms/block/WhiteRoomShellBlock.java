package com.kskeskin.backrooms.block;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import com.kskeskin.backrooms.world.WhiteRoom;

/**
 * Wall of a white room: the face pointing {@code facing} (into the room) is glowing white, every other face
 * looks like the ordinary wall of the level, so from outside the room is just a block of wall.
 */
public class WhiteRoomShellBlock extends Block {
	public enum Style implements StringRepresentable {
		WALLPAPER("wallpaper"), GARAGE_BASE("garage_base"), GARAGE_WALL("garage_wall");

		private final String name;

		Style(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);

	public WhiteRoomShellBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(STYLE, Style.WALLPAPER));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, STYLE);
	}

	/** The direction of the white face for a {@link WhiteRoom} shell part. */
	public static Direction direction(int part) {
		return switch (part - WhiteRoom.SHELL) {
			case 0 -> Direction.NORTH;
			case 1 -> Direction.EAST;
			case 2 -> Direction.SOUTH;
			default -> Direction.WEST;
		};
	}
}
