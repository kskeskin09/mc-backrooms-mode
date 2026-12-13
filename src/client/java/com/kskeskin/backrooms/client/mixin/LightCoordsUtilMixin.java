package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;

import com.kskeskin.backrooms.client.FlashlightLight;

/**
 * Block light for drawing the world (vanilla's chunk builder and Sodium's both ask here): a flashlight beam
 * brightens the blocks it falls on (see FlashlightLight).
 */
@Mixin(LightCoordsUtil.class)
public abstract class LightCoordsUtilMixin {
	@Inject(method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"), cancellable = true)
	private static void backrooms$flashlight(LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos,
			CallbackInfoReturnable<Integer> cir) {
		int beam = FlashlightLight.blockLight(pos);
		if (beam <= 0) return;
		int v = cir.getReturnValueI();
		if (beam > LightCoordsUtil.block(v)) cir.setReturnValue(LightCoordsUtil.pack(beam, LightCoordsUtil.sky(v)));
	}
}
