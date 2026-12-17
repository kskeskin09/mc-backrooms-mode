package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.TrainEntity;

/** The train; its windows and headlights glow. Culled by the whole train, not just the nose. */
public class TrainRenderer extends MobRenderer<TrainEntity, LivingEntityRenderState, TrainModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/train.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/train_glow.png"));

	public TrainRenderer(EntityRendererProvider.Context context) {
		super(context, new TrainModel(TrainModel.createLayer().bakeRoot()), 0.0F);
		addLayer(new EyesLayer<LivingEntityRenderState, TrainModel>(this) {
			@Override
			public RenderType renderType() {
				return GLOW;
			}
		});
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}

	@Override
	protected boolean shouldShowName(TrainEntity entity, double distance) {
		return false;
	}

	@Override
	protected AABB getBoundingBoxForCulling(TrainEntity entity, float partialTicks) {
		return entity.fullBox();
	}
}
