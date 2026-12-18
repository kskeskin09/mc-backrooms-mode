package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

import com.kskeskin.backrooms.client.render.MirroredRenderState;

/**
 * Washroom mirrors: a reflection is the avatar mirror-inverted (left and right swapped in the model's own space,
 * after it was turned), so the hand with the flashlight, the skin and every movement show up the right way round.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMirrorMixin {
	@Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
	private void backrooms$mirror(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
		if (((MirroredRenderState) state).backrooms$mirrored()) poseStack.scale(-1.0F, 1.0F, 1.0F);
	}

	/** States are filled anew for every avatar: only the reflection renderer marks one. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("HEAD"))
	private void backrooms$notMirrored(net.minecraft.world.entity.Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		((MirroredRenderState) state).backrooms$setMirrored(false);
	}
}
