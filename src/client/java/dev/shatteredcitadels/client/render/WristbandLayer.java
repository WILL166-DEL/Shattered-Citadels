package dev.shatteredcitadels.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.map.MapGear;

/** The wristband on the left arm of every player who wears one. */
public final class WristbandLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(ShatteredCitadels.id("wristband"), "main");

	private static final class Band extends EntityModel<EntityRenderState> {
		private Band(ModelPart root) {
			super(root);
		}
	}

	private final Band band;

	public WristbandLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart root) {
		super(parent);
		band = new Band(root);
	}

	/** Around the lower arm, with a small raised screen on the outside. */
	public static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("band", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1.4F, 5.8F, -2.4F, 5, 2, 5)
				.texOffs(0, 8).addBox(3.1F, 4.6F, -1.5F, 1, 4, 3), PartPose.ZERO);
		return LayerDefinition.create(mesh, 32, 16);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(state.id) instanceof Player player)
				|| MapGear.wrist(player).isEmpty()) {
			return;
		}

		poseStack.pushPose();
		getParentModel().leftArm.translateAndRotate(poseStack);
		collector.submitModel(band, state, poseStack, RenderTypes.entityCutout(ShatteredCitadels.id("textures/entity/wristband.png")), light,
				OverlayTexture.NO_OVERLAY, state.outlineColor, null);

		if (MapGear.isLinked(MapGear.wrist(player))) {
			collector.order(1).submitModel(band, state, poseStack, RenderTypes.eyes(ShatteredCitadels.id("textures/entity/wristband_glow.png")), light,
					OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}

		poseStack.popPose();
	}
}
