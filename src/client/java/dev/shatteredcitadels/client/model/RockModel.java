package dev.shatteredcitadels.client.model;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import dev.shatteredcitadels.ShatteredCitadels;

/** A lumpy rock, used for boulders, magma shells, meteors and void orbs. */
public final class RockModel extends EntityModel<EntityRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(ShatteredCitadels.id("rock"), "main");

	public RockModel(ModelPart root) {
		super(root);
	}

	public static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("rock", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -5, -5, 10, 10, 10)
				.texOffs(0, 0).addBox(-6, -3, -3, 12, 6, 6)
				.texOffs(0, 0).addBox(-3, -6, -3, 6, 12, 6)
				.texOffs(0, 0).addBox(-3, -3, -6, 6, 6, 12), PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 32);
	}
}
