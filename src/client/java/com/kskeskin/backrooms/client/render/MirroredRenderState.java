package com.kskeskin.backrooms.client.render;

/** Added to AvatarRenderState (mixin): this avatar is a reflection, drawn mirrored left to right. */
public interface MirroredRenderState {
	boolean backrooms$mirrored();

	void backrooms$setMirrored(boolean mirrored);
}
