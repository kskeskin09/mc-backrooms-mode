package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** The Weeping: a humanoid with both arms reaching forward, a little crooked. */
public class WeeperModel extends HumanoidModel<HumanoidRenderState> {
	public WeeperModel(ModelPart root) {
		super(root);
	}

	@Override
	public void setupAnim(HumanoidRenderState state) {
		super.setupAnim(state);
		rightArm.xRot = -1.45F;
		rightArm.yRot = -0.12F;
		rightArm.zRot = 0.05F;
		leftArm.xRot = -1.35F;
		leftArm.yRot = 0.18F;
		leftArm.zRot = -0.05F;
		// head bowed a little, tilted
		head.xRot = Math.max(head.xRot, 0.0F) + 0.25F;
		head.zRot = 0.12F;
	}
}
