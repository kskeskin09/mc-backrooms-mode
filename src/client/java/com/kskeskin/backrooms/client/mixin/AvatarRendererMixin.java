package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModItems;

/**
 * First person hands: while wearing the hazmat jacket, the arms are drawn with a yellow sleeve
 * and a black rubber glove instead of the player's skin.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	private static final Identifier HAZMAT_ARMS = BackroomsMod.id("textures/entity/hazmat_arms.png");

	@ModifyVariable(method = "renderHand", at = @At("HEAD"), argsOnly = true)
	private Identifier backrooms$hazmatArms(Identifier skin) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && client.player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.HAZMAT_CHESTPLATE)) {
			return HAZMAT_ARMS;
		}
		return skin;
	}
}
