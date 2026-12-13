package com.kskeskin.backrooms.client.mixin;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Camera;

import com.kskeskin.backrooms.client.HeadMotion;

/** The Backrooms head motion (see HeadMotion): small yaw/pitch offsets and a roll around the view direction. */
@Mixin(Camera.class)
public abstract class CameraHeadMixin {
	@Shadow @Final private Quaternionf rotation;
	@Shadow @Final private Vector3f forwards;
	@Shadow @Final private Vector3f up;
	@Shadow @Final private Vector3f left;
	@Shadow private boolean detached;
	@Shadow @Final private static Vector3fc FORWARDS;
	@Shadow @Final private static Vector3fc UP;
	@Shadow @Final private static Vector3fc LEFT;

	private float[] backrooms$offsets = {0.0F, 0.0F};

	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float backrooms$yaw(float yRot) {
		if (detached) return yRot;
		return yRot + backrooms$offsets[0];
	}

	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float backrooms$pitch(float xRot) {
		if (detached) return xRot;
		return xRot + backrooms$offsets[1];
	}

	@Inject(method = "alignWithEntity", at = @At("HEAD"))
	private void backrooms$frame(float partialTicks, CallbackInfo ci) {
		Camera self = (Camera) (Object) this;
		net.minecraft.world.entity.Entity e = self.entity();
		backrooms$offsets = e == null ? new float[]{0.0F, 0.0F} : HeadMotion.frame(e.getViewYRot(partialTicks), e.getViewXRot(partialTicks));
	}

	@Inject(method = "setRotation(FF)V", at = @At("TAIL"))
	private void backrooms$roll(float yRot, float xRot, CallbackInfo ci) {
		float r = HeadMotion.roll();
		if (detached || r == 0.0F) return;
		rotation.rotateZ((float) Math.toRadians(r));
		FORWARDS.rotate(rotation, forwards);
		UP.rotate(rotation, up);
		LEFT.rotate(rotation, left);
	}
}
