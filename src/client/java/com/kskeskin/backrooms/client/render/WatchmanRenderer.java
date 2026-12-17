package com.kskeskin.backrooms.client.render;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.entity.WatchmanEntity;

/** The Watchman; its lantern glows (and lights the garage, see ClientScares.spots). */
public class WatchmanRenderer extends HumanoidMobRenderer<WatchmanEntity, HumanoidRenderState, WatchmanModel> {
	private static final Identifier TEXTURE = BackroomsMod.id("textures/entity/watchman.png");
	private static final RenderType GLOW = RenderTypes.eyes(BackroomsMod.id("textures/entity/watchman_glow.png"));

	public WatchmanRenderer(EntityRendererProvider.Context context) {
		super(context, new WatchmanModel(WatchmanModel.createLayer().bakeRoot()), 0.5F);
		addLayer(new EyesLayer<HumanoidRenderState, WatchmanModel>(this) {
			@Override
			public RenderType renderType() {
				return GLOW;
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
	protected boolean shouldShowName(WatchmanEntity entity, double distance) {
		return false;
	}
}
