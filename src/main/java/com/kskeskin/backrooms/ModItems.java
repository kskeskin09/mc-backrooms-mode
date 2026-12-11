package com.kskeskin.backrooms;

import java.util.List;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** The yellow hazmat suit found in the supply barrel when you wake up in Level 0. Unbreakable. */
public final class ModItems {
	public static final ResourceKey<EquipmentAsset> HAZMAT_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, BackroomsMod.id("hazmat"));

	public static final ArmorMaterial HAZMAT = new ArmorMaterial(
			0,
			Map.of(
					ArmorType.HELMET, 1,
					ArmorType.CHESTPLATE, 3,
					ArmorType.LEGGINGS, 2,
					ArmorType.BOOTS, 1,
					ArmorType.BODY, 3),
			10,
			SoundEvents.ARMOR_EQUIP_LEATHER,
			0.0F,
			0.0F,
			ItemTags.REPAIRS_LEATHER_ARMOR,
			HAZMAT_ASSET);

	public static final Item HAZMAT_HELMET = register("hazmat_helmet", ArmorType.HELMET);
	public static final Item HAZMAT_CHESTPLATE = register("hazmat_chestplate", ArmorType.CHESTPLATE);
	public static final Item HAZMAT_LEGGINGS = register("hazmat_leggings", ArmorType.LEGGINGS);
	public static final Item HAZMAT_BOOTS = register("hazmat_boots", ArmorType.BOOTS);

	private ModItems() {
	}

	private static Item register(String name, ArmorType type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BackroomsMod.id(name));
		Item item = new Item(new Item.Properties()
				.humanoidArmor(HAZMAT, type)
				.component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
				.setId(key));
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	/** One full suit (4 pieces). */
	public static List<ItemStack> suit() {
		return List.of(new ItemStack(HAZMAT_HELMET), new ItemStack(HAZMAT_CHESTPLATE),
				new ItemStack(HAZMAT_LEGGINGS), new ItemStack(HAZMAT_BOOTS));
	}

	public static void init() {
	}
}
