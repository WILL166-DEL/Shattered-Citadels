package dev.shatteredcitadels.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.boss.Move;
import dev.shatteredcitadels.client.model.BossModel;

public final class BossRenderer extends LivingEntityRenderer<CitadelBoss, BossRenderState, BossModel> {
	private final BossKind kind;
	private final Identifier texture;

	public BossRenderer(EntityRendererProvider.Context context, BossKind kind) {
		super(context, new BossModel(context.bakeLayer(BossModel.layer(kind))), kind.width * 0.55F);
		this.kind = kind;
		this.texture = ShatteredCitadels.id("textures/entity/" + kind.id() + ".png");
		addLayer(new GlowLayer(this, kind));
	}

	@Override
	public Identifier getTextureLocation(BossRenderState state) {
		return texture;
	}

	@Override
	public BossRenderState createRenderState() {
		return new BossRenderState();
	}

	@Override
	public void extractRenderState(CitadelBoss boss, BossRenderState state, float partialTick) {
		super.extractRenderState(boss, state, partialTick);
		Move move = boss.move();
		state.kind = kind;
		state.phase = boss.phase();
		state.pose = move == null ? null : move.pose();
		state.collapse = boss.deathTime > 0 ? Math.min(1, (boss.deathTime + partialTick) / 45) : 0;

		if (move != null) {
			float time = boss.moveTicks() + partialTick;
			state.windup = Mth.clamp(time / move.windup(), 0, 1);
			state.release = Mth.clamp((time - move.windup()) / 5, 0, 1);
			state.settle = Mth.clamp((move.duration() - time) / 10, 0, 1);
		} else {
			state.windup = state.release = state.settle = 0;
		}

		state.moveTime = move == null ? 0 : boss.moveTicks() + partialTick;
		state.moveWindup = move == null ? 1 : move.windup();
		state.flinch = boss.hurtTime > 0 && boss.deathTime == 0 ? Mth.clamp((boss.hurtTime - partialTick) / 10, 0, 1) : 0;
		boss.motion.update(boss, partialTick);
		state.airborne = boss.motion.airborne;
		state.forward = boss.motion.forward;
		state.side = boss.motion.side;
		state.lean = boss.motion.lean;
		// The red flash of a dying mob would hide the whole death animation.
		state.hasRedOverlay = boss.hurtTime > 5 && boss.deathTime == 0;
	}

	@Override
	protected void scale(BossRenderState state, PoseStack poseStack) {
		poseStack.scale(kind.scale, kind.scale, kind.scale);
	}

	/** Bosses sink down instead of tipping over. */
	@Override
	protected float getFlipDegrees() {
		return 0;
	}

	/** The boss bar already says who it is. */
	@Override
	protected boolean shouldShowName(CitadelBoss boss, double distance) {
		return false;
	}

	@Override
	protected AABB getBoundingBoxForCulling(CitadelBoss boss) {
		return super.getBoundingBoxForCulling(boss).inflate(4);
	}

	/** Eyes, cores and cracks shine in the dark, brighter in later phases and before an attack. */
	private static final class GlowLayer extends RenderLayer<BossRenderState, BossModel> {
		private final RenderType glow;

		private GlowLayer(RenderLayerParent<BossRenderState, BossModel> parent, BossKind kind) {
			super(parent);
			glow = RenderTypes.eyes(ShatteredCitadels.id("textures/entity/" + kind.id() + "_glow.png"));
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, BossRenderState state, float yRot, float xRot) {
			if (state.isInvisible) {
				return;
			}

			float pulse = 0.55F + 0.12F * state.phase + 0.1F * Mth.sin(state.ageInTicks * 0.1F * state.phase) + 0.3F * state.windup * state.settle;
			int level = Mth.clamp((int) (pulse * (1 - state.collapse) * 255), 0, 255);
			int color = 0xFF000000 | level << 16 | level << 8 | level;
			collector.order(1).submitModel(getParentModel(), state, poseStack, glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					color, (TextureAtlasSprite) null, state.outlineColor, null);
		}
	}
}
