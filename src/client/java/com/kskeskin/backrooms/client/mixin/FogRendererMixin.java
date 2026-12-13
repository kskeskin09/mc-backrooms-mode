package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;

import com.kskeskin.backrooms.client.Level3Client;

/** Level 3 power cut: pitch black fog a few blocks away (further with your flashlight on). */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	private static void backrooms$darken(FogData data) {
		float end = Level3Client.fogEnd();
		if (data == null || end < 0) return;
		float start = Level3Client.fogStart();
		data.environmentalStart = start;
		data.environmentalEnd = Math.min(data.environmentalEnd, end);
		data.renderDistanceStart = start;
		data.renderDistanceEnd = Math.min(data.renderDistanceEnd, end);
		data.skyEnd = Math.min(data.skyEnd, end);
		data.cloudEnd = Math.min(data.cloudEnd, end);
		if (data.color != null) data.color.set(0.0F, 0.0F, 0.0F, 1.0F);
	}

	@Inject(method = "setupFog", at = @At("RETURN"))
	private void backrooms$setupFog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkness, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
		backrooms$darken(cir.getReturnValue());
		com.kskeskin.backrooms.client.GhostTrainClient.fog(cir.getReturnValue());
	}

	@Inject(method = "updateBuffer(Lnet/minecraft/client/renderer/fog/FogData;)V", at = @At("HEAD"))
	private void backrooms$updateBuffer(FogData data, CallbackInfo ci) {
		backrooms$darken(data);
		com.kskeskin.backrooms.client.GhostTrainClient.fog(data);
	}
}
