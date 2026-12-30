package dev.shatteredcitadels.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossProjectile;
import dev.shatteredcitadels.client.model.RockModel;

public final class BossProjectileRenderer extends EntityRenderer<BossProjectile, BossProjectileRenderer.State> {
	private final RockModel model;

	public BossProjectileRenderer(EntityRendererProvider.Context context) {
		super(context);
		model = new RockModel(context.bakeLayer(RockModel.LAYER));
	}

	public static final class State extends EntityRenderState {
		private BossProjectile.Kind kind = BossProjectile.Kind.BOULDER;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BossProjectile projectile, State state, float partialTick) {
		super.extractRenderState(projectile, state, partialTick);
		state.kind = projectile.kind();
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0, 0.4F, 0);
		poseStack.mulPose(Axis.YP.rotationDegrees(state.ageInTicks * 13));
		poseStack.mulPose(Axis.XP.rotationDegrees(state.ageInTicks * 17));
		poseStack.scale(state.kind.size, state.kind.size, state.kind.size);
		int light = state.kind == BossProjectile.Kind.BOULDER ? state.lightCoords : LightCoordsUtil.FULL_BRIGHT;
		collector.submitModel(model, state, poseStack, RenderTypes.entityCutout(ShatteredCitadels.id("textures/entity/" + state.kind.texture() + ".png")),
				light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}
}
