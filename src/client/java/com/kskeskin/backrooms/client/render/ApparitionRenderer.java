package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.ApparitionEntity;

/** Client-only scare figures (see ClientScares). */
public class ApparitionRenderer extends HumanoidMobRenderer<ApparitionEntity, ApparitionRenderState, ApparitionModel> {
	private static final Identifier SHADOW = BackroomsMod.id("textures/entity/apparition.png");
	private static final Identifier FACE = BackroomsMod.id("textures/entity/apparition_face.png");
	private static final Identifier COAT = BackroomsMod.id("textures/entity/apparition_coat.png");
	private static final Identifier COAT_BLOODY = BackroomsMod.id("textures/entity/apparition_coat_bloody.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/apparition_eyes.png"));

	public ApparitionRenderer(EntityRendererProvider.Context context) {
		super(context, new ApparitionModel(ApparitionModel.createLayer().bakeRoot()), 0.0F);
		addLayer(new EyesLayer<ApparitionRenderState, ApparitionModel>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public ApparitionRenderState createRenderState() {
		return new ApparitionRenderState();
	}

	@Override
	public Identifier getTextureLocation(ApparitionRenderState state) {
		return switch (state.variant) {
			case ApparitionEntity.FACE -> FACE;
			case ApparitionEntity.COAT -> COAT;
			case ApparitionEntity.COAT_BLOODY -> COAT_BLOODY;
			default -> SHADOW;
		};
	}

	@Override
	protected boolean shouldShowName(ApparitionEntity entity, double distance) {
		return false;
	}

	@Override
	public void extractRenderState(ApparitionEntity entity, ApparitionRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.variant = entity.variant;
		state.isPassenger = entity.variant == ApparitionEntity.SITTING;
		state.walkAnimationPos = 0.0F;
		state.walkAnimationSpeed = 0.0F;
	}
}
