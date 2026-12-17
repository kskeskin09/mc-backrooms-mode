package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Level 8's hand: a long grey arm coming up out of the blood, the fingers open; they close when it has you.
 * Texture textures/entity/hand.png (64x64).
 */
public class HandModel extends EntityModel<HandRenderState> {
	private final ModelPart[] fingers = new ModelPart[4];
	private final ModelPart thumb;

	public HandModel(ModelPart root) {
		super(root);
		ModelPart palm = root.getChild("arm").getChild("palm");
		for (int i = 0; i < 4; i++) fingers[i] = palm.getChild("finger" + i);
		thumb = palm.getChild("thumb");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition arm = root.addOrReplaceChild("arm", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -30.0F, -3.0F, 6, 30, 6),
				PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, 0.25F, 0.0F, 0.0F));
		PartDefinition palm = arm.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(24, 0).addBox(-4.0F, -8.0F, -2.0F, 8, 8, 4),
				PartPose.offset(0.0F, -30.0F, 0.0F));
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
		float grip = state.phase == 1 ? 1.0F : 0.0F;
		float twitch = (float) Math.sin(state.ageInTicks * 1.7F) * 0.08F;
		for (int i = 0; i < 4; i++) fingers[i].xRot = -0.25F + grip * 1.6F + twitch * (i % 2 == 0 ? 1 : -1);
		thumb.xRot = grip * 0.9F;
	}
}
