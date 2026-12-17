package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.HandEntity;

/** Level 8's hand. Phase 0 rising (open), 1 reaching / gripping, 2 letting go. */
public class HandRenderer extends MobRenderer<HandEntity, HandRenderState, HandModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/hand.png");

	public HandRenderer(EntityRendererProvider.Context context) {
		super(context, new HandModel(HandModel.createLayer().bakeRoot()), 0.0F);
	}

	@Override
	public HandRenderState createRenderState() {
		return new HandRenderState();
	}

	@Override
	public Identifier getTextureLocation(HandRenderState state) {
		return TEXTURE;
	}

	@Override
	protected boolean shouldShowName(HandEntity entity, double distance) {
		return false;
	}

	@Override
	public void extractRenderState(HandEntity entity, HandRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.phase = entity.phase();
	}
}
