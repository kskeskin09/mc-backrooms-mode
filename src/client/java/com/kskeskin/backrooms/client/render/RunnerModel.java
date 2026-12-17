package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Level 5's runner: a thin grey figure, bent forward, limbs flailing as it runs. textures/entity/runner.png (64x64). */
public class RunnerModel extends HumanoidModel<HumanoidRenderState> {
	public RunnerModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(HumanoidRenderState state) {
		super.setupAnim(state);
		float swing = state.walkAnimationPos * 0.9F;
		// wild, too-long strides; arms thrown back and forth
		rightArm.xRot = (float) Math.cos(swing) * 1.9F;
		leftArm.xRot = (float) Math.cos(swing + Math.PI) * 1.9F;
		rightLeg.xRot = (float) Math.cos(swing + Math.PI) * 1.5F;
		leftLeg.xRot = (float) Math.cos(swing) * 1.5F;
		head.xRot = -0.2F;
		head.zRot = (float) Math.sin(swing * 0.5F) * 0.25F;
	}
}
