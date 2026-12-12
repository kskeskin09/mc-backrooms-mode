package com.kskeskin.backrooms.flashlight;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import com.kskeskin.backrooms.BackroomsMod;

/** Flashlight, battery and the invisible beam light. */
public final class FlashlightContent {
	/** One battery lasts this long with the flashlight on the whole time (150 s). */
	public static final int BATTERY_TICKS = 150 * 20;

	public static final Block BEAM_LIGHT = registerBlock("flashlight_light", FlashlightLightBlock::new,
			BlockBehaviour.Properties.of()
					.replaceable()
					.noCollision()
					.noLootTable()
					.noOcclusion()
					.strength(-1.0F, 3600000.0F)
					.pushReaction(PushReaction.DESTROY)
					.lightLevel(state -> state.getValue(FlashlightLightBlock.LEVEL)));

	public static final Item FLASHLIGHT = registerItem("flashlight", FlashlightItem::new, new Item.Properties().stacksTo(1));
	public static final Item BATTERY = registerItem("battery", Item::new, new Item.Properties().durability(BATTERY_TICKS));

	private FlashlightContent() {
	}

	private static Block registerBlock(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	private static Item registerItem(String name, java.util.function.Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	public static void init() {
		Flashlight.init();
	}
}
