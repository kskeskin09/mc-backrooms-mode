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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import com.kskeskin.backrooms.block.ExitDoorBlock;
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
			props(MapColor.SNOW, SoundType.GLASS).randomTicks()
					.lightLevel(state -> state.getValue(FlickeringLightBlock.LIT) ? 15 : 3));
	public static final Block NERVOUS_FLICKERING_LIGHT = register("nervous_flickering_light", p -> new FlickeringLightBlock(p, true),
			props(MapColor.SNOW, SoundType.GLASS).randomTicks()
					.lightLevel(state -> state.getValue(FlickeringLightBlock.LIT) ? 15 : 3));
	public static final Block BROKEN_FLUORESCENT_LIGHT = register("broken_fluorescent_light", Block::new,
			props(MapColor.COLOR_LIGHT_GRAY, SoundType.GLASS));
	public static final Block EXIT_DOOR = register("exit_door", ExitDoorBlock::new, props(MapColor.COLOR_GRAY, SoundType.METAL));
	/** Spray painted arrows and "STAY TOGETHER" on the wallpaper. */
	public static final Block WALL_DECAL = register("wall_decal", WallDecalBlock::new, props(MapColor.COLOR_YELLOW, SoundType.WOOL));

	private ModBlocks() {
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
