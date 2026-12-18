package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;

import com.kskeskin.backrooms.client.render.MirroredRenderState;

@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements MirroredRenderState {
	@Unique
	private boolean backrooms$mirrored;

	@Override
	public boolean backrooms$mirrored() {
		return backrooms$mirrored;
	}

	@Override
	public void backrooms$setMirrored(boolean mirrored) {
		backrooms$mirrored = mirrored;
	}
}
