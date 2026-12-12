package com.kskeskin.backrooms.flashlight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Right click: switch the flashlight on or off. It only shines while there is a charged battery in the inventory. */
public class FlashlightItem extends Item {
	public FlashlightItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) Flashlight.toggle(sp);
		// just the click of the switch: no arm swing
		return InteractionResult.CONSUME;
	}
}
