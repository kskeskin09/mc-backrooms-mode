package com.kskeskin.backrooms;

import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.kskeskin.backrooms.block.ExitDoorBlock;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.block.MotionLightBlock;
import com.kskeskin.backrooms.block.WallDecalLikeBlock;
import com.kskeskin.backrooms.block.WhiteRoomShellBlock;
import com.kskeskin.backrooms.block.FlickeringLightBlock;
import com.kskeskin.backrooms.block.WallDecalBlock;

/**
 * Level 0 blocks. All of them are unbreakable like bedrock (which also makes them immovable for pistons).
 */
public final class ModBlocks {
	public static final Block WALLPAPER = register("yellow_wallpaper", Block::new, props(MapColor.COLOR_YELLOW, SoundType.WOOL));
	public static final Block DAMP_CARPET = register("damp_carpet", Block::new, props(MapColor.TERRACOTTA_YELLOW, SoundType.WOOL));
	public static final Block CEILING_TILE = register("ceiling_tile", Block::new, props(MapColor.SAND, SoundType.STONE));
	public static final Block FLUORESCENT_LIGHT = register("fluorescent_light", Block::new,
			props(MapColor.SNOW, SoundType.GLASS).lightLevel(state -> 15));
	public static final Block FLICKERING_LIGHT = register("flickering_light", FlickeringLightBlock::new,
			props(MapColor.SNOW, SoundType.GLASS)
					.lightLevel(state -> state.getValue(FlickeringLightBlock.LIT) ? 15 : 3));
	public static final Block NERVOUS_FLICKERING_LIGHT = register("nervous_flickering_light", p -> new FlickeringLightBlock(p, true),
			props(MapColor.SNOW, SoundType.GLASS)
					.lightLevel(state -> state.getValue(FlickeringLightBlock.LIT) ? 15 : 3));
	public static final Block BROKEN_FLUORESCENT_LIGHT = register("broken_fluorescent_light", Block::new,
			props(MapColor.COLOR_LIGHT_GRAY, SoundType.GLASS));
	public static final Block EXIT_DOOR = register("exit_door", ExitDoorBlock::new, props(MapColor.COLOR_BROWN, SoundType.WOOD).noOcclusion());
	/**
	 * The Level 0 exit (Kerem 2026-12-18): a door-sized patch of wallpaper you can walk into (no collision, no
	 * suffocation); stepping into it takes you to Level 1 (LevelTransition).
	 */
	public static final Block EXIT_WALL = register("exit_wall", Block::new, props(MapColor.COLOR_YELLOW, SoundType.WOOL)
			.noCollision()); // no collision also means no suffocation and no in-wall view (both follow blocksMotion)
	/** Red spray painted arrows and ring around the exit wall. */
	public static final Block EXIT_MARK = register("exit_mark", com.kskeskin.backrooms.block.ExitMarkBlock::new, props(MapColor.COLOR_YELLOW, SoundType.WOOL));
	/** Spray painted arrows and "STAY TOGETHER" on the wallpaper. */
	public static final Block WALL_DECAL = register("wall_decal", WallDecalBlock::new, props(MapColor.COLOR_YELLOW, SoundType.WOOL));

	// ---- the white room behind exit doors
	public static final Block WHITE_ROOM_FLOOR = register("white_room_floor", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block WHITE_ROOM_LIGHT = register("white_room_light", Block::new,
			props(MapColor.SNOW, SoundType.GLASS).lightLevel(state -> 15));
	/** Wall of the white room: white on the inside, ordinary level wall on the outside. */
	public static final Block WHITE_ROOM_SHELL = register("white_room_shell", WhiteRoomShellBlock::new, props(MapColor.SNOW, SoundType.STONE));

	// ---- Level 1: the parking garage
	public static final Block GARAGE_FLOOR = register("garage_floor", Block::new, props(MapColor.COLOR_GRAY, SoundType.STONE));
	public static final Block GARAGE_LINE = register("garage_line", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block GARAGE_WALL_BASE = register("garage_wall_base", Block::new, props(MapColor.COLOR_YELLOW, SoundType.STONE));
	public static final Block GARAGE_WALL = register("garage_wall", Block::new, props(MapColor.QUARTZ, SoundType.STONE));
	public static final Block GARAGE_STAIRS = register("garage_stairs",
			p -> new StairBlock(Blocks.STONE.defaultBlockState(), p), props(MapColor.COLOR_GRAY, SoundType.STONE));
	public static final Block GARAGE_CEILING = register("garage_ceiling", Block::new, props(MapColor.STONE, SoundType.STONE));
	/** Fluorescent light with a motion sensor (dark until someone comes near). */
	public static final Block MOTION_LIGHT = register("motion_light", MotionLightBlock::new,
			props(MapColor.SNOW, SoundType.GLASS).lightLevel(state -> state.getValue(MotionLightBlock.LIT) ? 13 : 0)); // Kerem 2026-12-18: smaller lit area (was 15)
	public static final Block FIRE_DOOR = register("fire_door", FireDoorBlock::new, props(MapColor.COLOR_RED, SoundType.METAL).noOcclusion());
	/** Level 3 -> 4: grey steel door with a "STAFF" plate and a cream handle; behaves like the fire doors. */
	public static final Block STAFF_DOOR = register("staff_door", FireDoorBlock::new, props(MapColor.COLOR_GRAY, SoundType.METAL).noOcclusion());
	/** Dim green emergency exit sign over the fire door (front = sign, back = white room). */
	public static final Block EXIT_SIGN = register("exit_sign", WallDecalLikeBlock::new,
			props(MapColor.COLOR_GREEN, SoundType.STONE).lightLevel(state -> 4));

	// ---- Level 3: the shelter
	public static final Block BUNKER_FLOOR = register("bunker_floor", Block::new, props(MapColor.STONE, SoundType.STONE));
	/** Lower half of the tunnel walls: dark green paint. */
	public static final Block BUNKER_WALL = register("bunker_wall", Block::new, props(MapColor.COLOR_GREEN, SoundType.STONE));
	/** Upper half of the tunnel walls: dirty white paint. */
	public static final Block BUNKER_WALL_UPPER = register("bunker_wall_upper", Block::new, props(MapColor.QUARTZ, SoundType.STONE));
	public static final Block BUNKER_CEILING = register("bunker_ceiling", Block::new, props(MapColor.STONE, SoundType.STONE));
	/** Middle tube of a ceiling fitting: gives the light. */
	public static final Block BUNKER_LIGHT = register("bunker_light", com.kskeskin.backrooms.block.BunkerLightBlock::new,
			props(MapColor.SNOW, SoundType.GLASS).lightLevel(state -> state.getValue(com.kskeskin.backrooms.block.BunkerLightBlock.LIT) ? 15 : 0));
	/** Side tubes of a fitting (they glow but give no light of their own). */
	public static final Block BUNKER_LIGHT_SIDE = register("bunker_light_side", com.kskeskin.backrooms.block.BunkerLightBlock::new,
			props(MapColor.SNOW, SoundType.GLASS));
	/** Green EXIT light over the Level 3 exit fire door: the sign glows, seen from 10 blocks in the dark; soft light. */
	public static final Block BUNKER_EXIT_LIGHT = register("bunker_exit_light", WallDecalLikeBlock::new,
			props(MapColor.COLOR_GREEN, SoundType.GLASS).lightLevel(state -> 6));
	/** Upper wall with red painted writing on it. */
	public static final Block BUNKER_WRITING = register("bunker_writing", com.kskeskin.backrooms.block.BunkerWritingBlock::new,
			props(MapColor.QUARTZ, SoundType.STONE));

	// ---- Level 4: the train station
	/** Hanging track sign ("<- 2" / "3 ->"), two blocks wide. */
	public static final Block STATION_SIGN = register("station_sign", com.kskeskin.backrooms.block.StationSignBlock::new,
			props(MapColor.COLOR_BLUE, SoundType.METAL).noOcclusion());
	/** Round platform clock, stopped. */
	public static final Block STATION_CLOCK = register("station_clock", com.kskeskin.backrooms.block.StationClockBlock::new,
			props(MapColor.SNOW, SoundType.METAL).noOcclusion());
	/** Platform clock in front of the stairs of an exit overpass; its time is the keypad code (Kerem). */
	public static final Block CODE_CLOCK = register("code_clock", com.kskeskin.backrooms.block.CodeClockBlock::new,
			props(MapColor.SNOW, SoundType.METAL).noOcclusion());
	/** 4-digit keypad beside an exit door (Kerem); its little lamp glows green or red. */
	public static final Block KEYPAD = register("keypad", com.kskeskin.backrooms.block.KeypadBlock::new,
			props(MapColor.METAL, SoundType.METAL).lightLevel(state -> state.getValue(com.kskeskin.backrooms.block.KeypadBlock.LIGHT) == 0 ? 0 : 4));
	/** Closed roller shutter at the ends of the overpass. */
	public static final Block ROLLER_SHUTTER = register("roller_shutter", Block::new, props(MapColor.METAL, SoundType.METAL));
	/** Steel body of a ticket gate (card reader on top). */
	public static final Block TICKET_GATE = register("ticket_gate", Block::new, props(MapColor.METAL, SoundType.METAL));

	// ---- Level 5: the metro tunnels
	/** Caged bulkhead lamp on the tunnel walls: dim light (reddish through the Level 5 block light tint). */
	public static final Block METRO_LAMP = register("metro_lamp", com.kskeskin.backrooms.block.MetroLampBlock::new,
			props(MapColor.COLOR_BLACK, SoundType.GLASS).noOcclusion().noCollision().lightLevel(state -> 13));   // Kerem: reach the rails
	/** Scare: a far tunnel lamp flares white for a moment (client-side only), then dies (METRO_LAMP_DEAD). */
	public static final Block METRO_LAMP_GLARE = register("metro_lamp_glare", com.kskeskin.backrooms.block.MetroLampBlock::new,
			props(MapColor.SNOW, SoundType.GLASS).noOcclusion().noCollision().lightLevel(state -> 15));
	public static final Block METRO_LAMP_DEAD = register("metro_lamp_dead", com.kskeskin.backrooms.block.MetroLampBlock::new,
			props(MapColor.COLOR_BLACK, SoundType.GLASS).noOcclusion().noCollision());
	/** Green EXIT light in the granite wall over a Level 5 exit (STAFF) door. */
	public static final Block METRO_EXIT_LIGHT = register("metro_exit_light", WallDecalLikeBlock::new,
			props(MapColor.COLOR_GREEN, SoundType.GLASS).lightLevel(state -> 6));

	public static final Block POOL_TILE = register("pool_tile", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_MOSAIC = register("pool_mosaic", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_STRIPE = register("pool_stripe", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_DRAIN = register("pool_drain", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_GRATE = register("pool_grate", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_LAMP = register("pool_lamp", Block::new, props(MapColor.SNOW, SoundType.STONE).lightLevel(state -> 15));
	/** A pool lamp that went out (only ever placed on a client, by a scare). */
	public static final Block POOL_LAMP_OFF = register("pool_lamp_off", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_RED_LAMP = register("pool_red_lamp", Block::new, props(MapColor.SNOW, SoundType.STONE).lightLevel(state -> 15));
	public static final Block POOL_STAIN = register("pool_stain", Block::new, props(MapColor.SNOW, SoundType.STONE));
	public static final Block POOL_STAIN_DARK = register("pool_stain_dark", Block::new, props(MapColor.SNOW, SoundType.STONE));
	/** Mirror over the pool washroom sinks: a sheet of glass, the mirrored room is built behind it (Kerem: it reflects). */
	public static final Block MIRROR = register("mirror", com.kskeskin.backrooms.block.MirrorBlock::new, props(MapColor.SNOW, SoundType.GLASS).noOcclusion());
	/** Just the tile face of the wall around a mirror (the mirrored room continues behind it). */
	public static final Block POOL_TILE_SKIN = register("pool_tile_skin", com.kskeskin.backrooms.block.WallFaceBlock::new, props(MapColor.SNOW, SoundType.STONE).noOcclusion());
	public static final Block POOL_SINK = register("pool_sink", com.kskeskin.backrooms.block.PoolSinkBlock::new, props(MapColor.SNOW, SoundType.STONE).noOcclusion());

	private ModBlocks() {
	}

	public static BlockState shell(WhiteRoomShellBlock.Style style, Direction whiteFace) {
		return WHITE_ROOM_SHELL.defaultBlockState()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, whiteFace)
				.setValue(WhiteRoomShellBlock.STYLE, style);
	}

	private static BlockBehaviour.Properties props(MapColor color, SoundType sound) {
		return BlockBehaviour.Properties.of()
				.mapColor(color)
				.sound(sound)
				.strength(-1.0F, 3600000.0F)
				.noLootTable()
				.isValidSpawn((state, level, pos, type) -> false);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, BackroomsMod.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	public static void init() {
		// Static initialisation registers everything.
	}
}
