package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.RunnerEntity;

/** The runner: always running flat out (it is moved by the server, so the stride is driven by time here). */
public class RunnerRenderer extends HumanoidMobRenderer<RunnerEntity, HumanoidRenderState, RunnerModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/runner.png");
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/runner_eyes.png"));

	public RunnerRenderer(EntityRendererProvider.Context context) {
		super(context, new RunnerModel(RunnerModel.createLayer().bakeRoot()), 0.0F);
		addLayer(new EyesLayer<HumanoidRenderState, RunnerModel>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}
		});
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return TEXTURE;
	}

	@Override
	protected boolean shouldShowName(RunnerEntity entity, double distance) {
		return false;
	}

	@Override
	public void extractRenderState(RunnerEntity entity, HumanoidRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.walkAnimationPos = state.ageInTicks * 1.3F;
		state.walkAnimationSpeed = 1.0F;
	}
}
