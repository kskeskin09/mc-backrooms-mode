package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Level 7's hand: a huge grey arm stretching out of the blood towards you, the fingers open; they close when it has
 * you. Built small and scaled {@link #SCALE} times (the hand ~2 blocks wide, Kerem); the arm is stretched to reach
 * the hand's spot (render state reach / lift). Texture textures/entity/hand.png (64x64).
 */
public class HandModel extends EntityModel<HandRenderState> {
	private static final float SCALE = 4.0F, ARM = 30.0F;
	private final ModelPart reach, arm, palm;
	private final ModelPart[] fingers = new ModelPart[4];
	private final ModelPart thumb;

	public HandModel(ModelPart root) {
		super(root);
		reach = root.getChild("reach");
		arm = reach.getChild("arm");
		palm = reach.getChild("palm");
		for (int i = 0; i < 4; i++) fingers[i] = palm.getChild("finger" + i);
		thumb = palm.getChild("thumb");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition reach = root.addOrReplaceChild("reach", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		reach.addOrReplaceChild("arm", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -ARM, -3.0F, 6, 30, 6), PartPose.ZERO);
		PartDefinition palm = reach.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(24, 0).addBox(-4.0F, -8.0F, -2.0F, 8, 8, 4),
				PartPose.offset(0.0F, -ARM, 0.0F));
		for (int i = 0; i < 4; i++) {
			palm.addOrReplaceChild("finger" + i, CubeListBuilder.create().texOffs(0, 36).addBox(-1.0F, -9.0F, -1.0F, 2, 9, 2),
					PartPose.offset(-3.0F + i * 2.0F, -8.0F, 0.0F));
		}
		palm.addOrReplaceChild("thumb", CubeListBuilder.create().texOffs(8, 36).addBox(-1.0F, -6.0F, -1.0F, 2, 6, 2),
				PartPose.offsetAndRotation(-4.0F, -3.0F, 0.0F, 0.0F, 0.0F, -0.9F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(HandRenderState state) {
		super.setupAnim(state);
		// the arm from its root in the blood to the hand: tilted forward (towards -z, where the entity faces) and
		// stretched to the right length; the hand at its end
		float out = Math.max(0.0F, state.reach), up = Math.max(0.05F, state.lift);
		float length = (float) Math.sqrt(out * out + up * up);
		float twitch = (float) Math.sin(state.ageInTicks * 1.7F) * 0.08F;
		reach.xScale = reach.yScale = reach.zScale = SCALE;
		reach.xRot = (float) Math.atan2(out, up) + twitch * 0.3F;
		float k = Math.max(0.05F, length * 16.0F / (ARM * SCALE));
		arm.yScale = k;
		palm.y = -ARM * k;
		// the hand bends up a little towards you
		palm.xRot = -0.35F * Math.min(1.0F, out / 3.0F);
		float grip = state.phase == 1 ? 1.0F : 0.0F;
		for (int i = 0; i < 4; i++) fingers[i].xRot = -0.25F + grip * 1.6F + twitch * (i % 2 == 0 ? 1 : -1);
		thumb.xRot = grip * 0.9F;
	}
}
