package com.kskeskin.backrooms.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.client.HeadMotion;

/** Asks for the Backrooms motion blur post effect while the view turns fast (see HeadMotion.blur), and the Old TV screen. */
@Mixin(GameRenderer.class)
public abstract class GameRendererBlurMixin {
	@Shadow @Final private List<Identifier> requestedPostEffects;
	@Shadow @Final private com.mojang.blaze3d.pipeline.RenderTarget mainRenderTarget;
	@Shadow @Final private com.mojang.blaze3d.resource.CrossFrameResourcePool resourcePool;

	/** The Old TV Camera screen (Kerem): after the HUD is drawn, so the hotbar, health and sanity are in the picture too. */
	@Inject(method = "render()V", at = @At("TAIL"))
	private void backrooms$oldTv(CallbackInfo ci) {
		com.kskeskin.backrooms.client.OldTv.apply(mainRenderTarget, resourcePool);
	}

	@Inject(method = "update(Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
	private void backrooms$motionBlur(DeltaTracker deltaTracker, CallbackInfo ci) {
		requestedPostEffects.removeIf(id -> id.getNamespace().equals("backrooms")
				&& (id.getPath().startsWith("motion_blur_") || id.getPath().startsWith("old_tv_")));
		Identifier blur = HeadMotion.blur();
		if (blur != null) requestedPostEffects.add(blur);
	}
}
