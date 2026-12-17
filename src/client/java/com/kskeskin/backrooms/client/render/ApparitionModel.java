package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

import com.kskeskin.backrooms.entity.ApparitionEntity;

/** Scare figures: a black standing / sitting shape, or only a pale face. */
public class ApparitionModel extends HumanoidModel<ApparitionRenderState> {
	public ApparitionModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(ApparitionRenderState state) {
		super.setupAnim(state);
		boolean face = state.variant == ApparitionEntity.FACE;
		body.visible = !face;
		rightArm.visible = !face;
		leftArm.visible = !face;
		rightLeg.visible = !face;
		leftLeg.visible = !face;
		hat.visible = false;
		// arms hang straight; the head a little down
		rightArm.xRot = state.variant == ApparitionEntity.SITTING ? -0.3F : 0.0F;
		leftArm.xRot = rightArm.xRot;
		rightArm.zRot = 0.0F;
		leftArm.zRot = 0.0F;
		head.xRot = face ? 0.0F : 0.15F;
	}
}
