package com.kskeskin.backrooms.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.entity.ReflectionEntity;

/**
 * A player's reflection in a washroom mirror: the player's own avatar (skin, suit, what is in the hands, every
 * movement), placed mirrored at the glass plane and drawn mirror-inverted (left and right swapped, see
 * AvatarRendererMirrorMixin). It stands in the mirrored room the world generator built behind the glass.
 */
public class ReflectionRenderer extends EntityRenderer<ReflectionEntity, AvatarRenderState> {
	public ReflectionRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.0F;
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new AvatarRenderState();
	}

	private static AbstractClientPlayer source(ReflectionEntity entity) {
		Entity e = entity.level().getEntity(entity.source);
		return e instanceof AbstractClientPlayer p && p.isAlive() && !p.isSpectator() && !p.isInvisible() ? p : null;
	}

	@Override
	public boolean shouldRender(ReflectionEntity entity, Frustum frustum, double x, double y, double z, float partialTick) {
		return source(entity) != null;
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void extractRenderState(ReflectionEntity entity, AvatarRenderState state, float partialTick) {
		AbstractClientPlayer player = source(entity);
		if (player == null) {
			super.extractRenderState(entity, state, partialTick);
			state.isInvisible = true;
			return;
		}
		EntityRenderer renderer = entityRenderDispatcher.getRenderer(player);
		renderer.extractRenderState(player, state, partialTick);
		// mirrored at the plane z = planeZ: the position flips, the body turns to face the other way round
		Vec3 at = player.getPosition(partialTick);
		state.x = at.x;
		state.y = at.y;
		state.z = 2 * entity.planeZ - at.z;
		state.bodyRot = 180.0F - state.bodyRot;
		// (entityType stays the player's: the dispatcher hands avatar states to the player renderer)
		state.nameTag = null;
		state.scoreText = null;
		state.isInvisible = false;
		state.outlineColor = net.minecraft.client.renderer.entity.state.EntityRenderState.NO_OUTLINE;
		((MirroredRenderState) state).backrooms$setMirrored(true);
	}

	@Override
	public void submit(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.isInvisible) return;
		AvatarRenderer<?> avatar = entityRenderDispatcher.getRenderer(state);
		if (avatar != null) avatar.submit(state, poseStack, collector, camera);
	}
}
