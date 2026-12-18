package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.HandEntity;

/** Level 7's hand. Phase 0 rising (open), 1 reaching / gripping, 2 letting go. */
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
	protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(HandEntity entity, float partialTicks) {
		double r = entity.reach() + 3.0;
		return new net.minecraft.world.phys.AABB(entity.getX() - r, entity.getY() - 2.0, entity.getZ() - r,
				entity.getX() + r, entity.getY() + entity.lift() + 4.0, entity.getZ() + r);
	}

	@Override
	protected boolean shouldShowName(HandEntity entity, double distance) {
		return false;
	}

	@Override
	public void extractRenderState(HandEntity entity, HandRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.phase = entity.phase();
		state.reach = entity.reach();
		state.lift = entity.lift();
	}
}
