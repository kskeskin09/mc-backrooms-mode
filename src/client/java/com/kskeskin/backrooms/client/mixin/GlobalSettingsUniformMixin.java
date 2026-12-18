package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.renderer.GlobalSettingsUniform;

import com.kskeskin.backrooms.client.OldTv;

/** Kerem: the Old TV picture keeps flickering in the pause menu, so the shaders' GameTime runs on the real clock then. */
@Mixin(GlobalSettingsUniform.class)
public abstract class GlobalSettingsUniformMixin {
	@ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private long backrooms$gameTime(long gameTime) {
		return OldTv.shaderGameTime(gameTime);
	}

	@ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float backrooms$partialTick(float partial) {
		return OldTv.shaderPartialTick(partial);
	}
}
