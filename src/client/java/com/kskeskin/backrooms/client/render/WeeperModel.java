package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/**
 * The Weeping (Kerem's design): 3 blocks tall, pitch black, thin and long-limbed, four arms (a long pair at the
 * shoulders, a shorter pair lower on the chest), a head with three eyes; the rest of its face is covered by a
 * mask only a shade lighter than its body. All four arms reach forward, a little crooked; the head hangs a bit.
 * Texture: textures/entity/weeper.png (128x64, made by tools/make_weeper.py).
 */
public class WeeperModel extends HumanoidModel<HumanoidRenderState> {
	private final ModelPart rightLowerArm;
	private final ModelPart leftLowerArm;

	public WeeperModel(ModelPart root) {
		super(root);
		rightLowerArm = root.getChild("right_lower_arm");
		leftLowerArm = root.getChild("left_lower_arm");
	}

	/** Model space: y grows downwards, the feet stand at y 24, so the top of the head is at y -24 (48 px = 3 blocks). */
	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8),
				PartPose.offset(0.0F, -14.0F, 0.0F));
		// HumanoidModel looks for the hat INSIDE the head (an empty one: no hat)
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, 0.0F, -2.0F, 8, 16, 4),
				PartPose.offset(0.0F, -14.0F, 0.0F));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 20).addBox(-2.0F, 0.0F, -2.0F, 4, 22, 4),
				PartPose.offset(-2.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 20).mirror().addBox(-2.0F, 0.0F, -2.0F, 4, 22, 4),
				PartPose.offset(2.0F, 2.0F, 0.0F));
		root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(56, 0).addBox(-2.0F, -1.5F, -1.5F, 3, 20, 3),
				PartPose.offset(-5.0F, -12.5F, 0.0F));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(68, 0).mirror().addBox(-1.0F, -1.5F, -1.5F, 3, 20, 3),
				PartPose.offset(5.0F, -12.5F, 0.0F));
		root.addOrReplaceChild("right_lower_arm", CubeListBuilder.create().texOffs(80, 0).addBox(-1.5F, -1.0F, -1.5F, 3, 17, 3),
				PartPose.offset(-5.0F, -6.0F, 0.0F));
		root.addOrReplaceChild("left_lower_arm", CubeListBuilder.create().texOffs(92, 0).mirror().addBox(-1.5F, -1.0F, -1.5F, 3, 17, 3),
				PartPose.offset(5.0F, -6.0F, 0.0F));
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(HumanoidRenderState state) {
		super.setupAnim(state);
		// the long upper arms reach forward, a little apart and crooked
		rightArm.xRot = -1.45F;
		rightArm.yRot = -0.12F;
		rightArm.zRot = 0.08F;
		leftArm.xRot = -1.35F;
		leftArm.yRot = 0.18F;
		leftArm.zRot = -0.06F;
		// the lower pair reaches too, lower and wider, out of step with the upper one
		float swing = (float) Math.cos(state.walkAnimationPos * 0.6662F) * 0.15F * state.walkAnimationSpeed;
		rightLowerArm.xRot = -1.05F + swing;
		rightLowerArm.yRot = -0.35F;
		rightLowerArm.zRot = 0.12F;
		leftLowerArm.xRot = -1.15F - swing;
		leftLowerArm.yRot = 0.4F;
		leftLowerArm.zRot = -0.1F;
		// head bowed a little, tilted
		head.xRot = Math.max(head.xRot, 0.0F) + 0.25F;
		head.zRot = 0.12F;
	}
}
