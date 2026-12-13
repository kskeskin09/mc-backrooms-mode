package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.LevelRenderer;

import com.kskeskin.backrooms.client.FlashlightLight;

/** Once a frame, before the level is drawn: move the flashlight beams (see FlashlightLight). */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererFrameMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void backrooms$flashlightBeams(CallbackInfo ci) {
		FlashlightLight.onFrame();
	}
}
