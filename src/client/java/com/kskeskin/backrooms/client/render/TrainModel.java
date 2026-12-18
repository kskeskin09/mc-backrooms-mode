package com.kskeskin.backrooms.client.render;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import com.kskeskin.backrooms.entity.TrainEntity;

/**
 * Level 4's train, one segment: boxy cars (TrainEntity.SEG_CARS, centred on the entity) (15 x 3.5 x 4 blocks) behind the nose. Built at 1/8 size and scaled up 8 times
 * (one texture pixel = half a block). Texture textures/entity/train.png (128x64): every car uses the same box.
 */
public class TrainModel extends EntityModel<LivingEntityRenderState> {
	private static final float SCALE = 8.0F;
	private final ModelPart train;

	public TrainModel(ModelPart root) {
		super(root);
		train = root.getChild("train");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition train = root.addOrReplaceChild("train", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		int car = TrainEntity.CAR * 2;   // 30 units = 15 blocks at 8x
		for (int i = 0; i < TrainEntity.SEG_CARS; i++) {
			train.addOrReplaceChild("car" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -8.0F, i * car + 0.25F - TrainEntity.SEG_CARS * car / 2.0F, 7, 8, car - 1),
					PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(LivingEntityRenderState state) {
		super.setupAnim(state);
		train.xScale = SCALE;
		train.yScale = SCALE;
		train.zScale = SCALE;
	}
}
