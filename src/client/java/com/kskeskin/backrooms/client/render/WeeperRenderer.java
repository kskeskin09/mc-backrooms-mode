package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.WeeperEntity;

/** Renders the Weeping (see WeeperModel). Frozen, its limbs stay exactly in place. */
public class WeeperRenderer extends HumanoidMobRenderer<WeeperEntity, HumanoidRenderState, WeeperModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/weeper.png");
	/** Its three eyes glow in the dark (Kerem): seen from 10 blocks, see Level3Client. */
	private static final RenderType EYES = RenderTypes.eyes(BackroomsMod.id("textures/entity/weeper_eyes.png"));

	public WeeperRenderer(EntityRendererProvider.Context context) {
		super(context, new WeeperModel(WeeperModel.createLayer().bakeRoot()), 0.55F);
		addLayer(new EyesLayer<HumanoidRenderState, WeeperModel>(this) {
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
	protected boolean shouldShowName(WeeperEntity entity, double distance) {
		return false;
	}

	@Override
	public void extractRenderState(WeeperEntity entity, HumanoidRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		if (entity.isFrozen()) {
			// no in-between frames while frozen: not even a tremble
			state.walkAnimationPos = entity.walkAnimation.position();
			state.walkAnimationSpeed = entity.walkAnimation.speed();
			state.ageInTicks = 0.0F;
		}
	}
}
