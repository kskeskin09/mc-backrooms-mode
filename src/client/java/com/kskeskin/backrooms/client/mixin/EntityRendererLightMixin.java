package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import com.kskeskin.backrooms.client.FlashlightLight;

/** Creatures and players in a flashlight beam are lit by it too. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererLightMixin {
	@Inject(method = "getBlockLightLevel", at = @At("RETURN"), cancellable = true)
	private void backrooms$flashlight(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int beam = FlashlightLight.blockLight(pos);
		if (beam > cir.getReturnValueI()) cir.setReturnValue(beam);
	}
}
