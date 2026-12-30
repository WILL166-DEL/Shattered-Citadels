package dev.shatteredcitadels.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

import dev.shatteredcitadels.ShatteredCitadels;

/** The vanilla dragon's model and movement with a different skin, and with cracks that glow. */
public final class AwakenedDragonRenderer extends EnderDragonRenderer {
	private static final RenderType SKIN = RenderTypes.entityCutout(ShatteredCitadels.id("textures/entity/awakened_dragon.png"));
	private static final RenderType GLOW = RenderTypes.eyes(ShatteredCitadels.id("textures/entity/awakened_dragon_glow.png"));

	private final EnderDragonModel model;

	public AwakenedDragonRenderer(EntityRendererProvider.Context context) {
		super(context);
		model = new EnderDragonModel(context.bakeLayer(ModelLayers.ENDER_DRAGON));
	}

	@Override
	public void submit(EnderDragonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.deathTime > 0) {
			// Vanilla's own dissolve with the rays of light.
			super.submit(state, poseStack, collector, camera);
			return;
		}

		poseStack.pushPose();
		float yaw = state.getHistoricalPos(7).yRot();
		float pitch = (float) (state.getHistoricalPos(5).y() - state.getHistoricalPos(10).y());
		poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
		poseStack.mulPose(Axis.XP.rotationDegrees(pitch * 10));
		poseStack.translate(0, 0, 1);
		poseStack.scale(-1, -1, 1);
		poseStack.translate(0, -1.501F, 0);
		collector.submitModel(model, state, poseStack, SKIN, state.lightCoords, OverlayTexture.pack(0, state.hasRedOverlay), state.outlineColor, null);
		collector.order(1).submitModel(model, state, poseStack, GLOW, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		poseStack.popPose();

		if (state.beamOffset != null) {
			submitCrystalBeams((float) state.beamOffset.x, (float) state.beamOffset.y, (float) state.beamOffset.z, state.ageInTicks, poseStack, collector, state.lightCoords);
		}
	}
}
