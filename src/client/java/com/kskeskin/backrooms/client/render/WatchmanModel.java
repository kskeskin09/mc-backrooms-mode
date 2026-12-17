package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/**
 * Level 1's Watchman (Kerem): a man-sized figure all in black with a fedora, holding an old lantern out in front of
 * him. Texture textures/entity/watchman.png (128x64, tools/make_scare_textures.py): the usual humanoid layout on the
 * left half, the hat and the lantern on the right half.
 */
public class WatchmanModel extends HumanoidModel<HumanoidRenderState> {
	public WatchmanModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.getChild("head");
		head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 0).addBox(-6.5F, -8.0F, -6.5F, 13, 1, 13), PartPose.ZERO);
		head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(64, 16).addBox(-4.5F, -12.0F, -4.5F, 9, 4, 9), PartPose.ZERO);
		PartDefinition arm = root.getChild("right_arm");
		arm.addOrReplaceChild("handle", CubeListBuilder.create().texOffs(64, 32).addBox(-2.0F, 10.0F, -1.0F, 2, 2, 2), PartPose.ZERO);
		arm.addOrReplaceChild("lantern", CubeListBuilder.create().texOffs(64, 40).addBox(-3.5F, 12.0F, -2.5F, 5, 7, 5), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(HumanoidRenderState state) {
		super.setupAnim(state);
		// the lantern arm is held out a little in front, swinging less than a free arm
		rightArm.xRot = rightArm.xRot * 0.35F - 0.45F;
		rightArm.zRot = 0.05F;
	}
}
