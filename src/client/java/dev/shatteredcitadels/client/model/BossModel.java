package dev.shatteredcitadels.client.model;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.Move;
import dev.shatteredcitadels.client.render.BossRenderState;

/** Animates all five bosses. Every model has the same bones; bones a boss does not use are empty. */
public final class BossModel extends EntityModel<BossRenderState> {
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart leftArm;
	private final ModelPart rightArm;
	private final ModelPart leftLeg;
	private final ModelPart rightLeg;
	private final ModelPart[] orbit = new ModelPart[4];

	public BossModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		leftArm = body.getChild("left_arm");
		rightArm = body.getChild("right_arm");
		leftLeg = root.getChild("left_leg");
		rightLeg = root.getChild("right_leg");

		for (int i = 0; i < orbit.length; i++) {
			orbit[i] = root.getChild("orbit" + (i + 1));
		}
	}

	public static ModelLayerLocation layer(BossKind kind) {
		return new ModelLayerLocation(ShatteredCitadels.id(kind.id()), "main");
	}

	private static float ease(float t) {
		return t * t * (3 - 2 * t);
	}

	@Override
	public void setupAnim(BossRenderState state) {
		super.setupAnim(state); // back to the rest pose
		boolean floating = state.kind.flying;
		float age = state.ageInTicks;
		float stride = state.walkAnimationPos * 0.45F;
		float walk = Math.min(1, state.walkAnimationSpeed);
		float breath = Mth.sin(age * 0.07F);

		if (state.kind != BossKind.ABYSSAL_MONOLITH) {
			head.yRot = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
			head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.6F;
		}

		if (floating) {
			body.y += breath * 1.5F;
			body.xRot = 0.06F;
			leftArm.y += Mth.sin(age * 0.09F) * 1.2F;
			rightArm.y += Mth.sin(age * 0.09F + 1.6F) * 1.2F;
			leftArm.zRot = -0.22F - breath * 0.05F;
			rightArm.zRot = 0.22F + breath * 0.05F;
		} else {
			// Heavy steps: the whole body sinks and leans with every stride.
			leftLeg.xRot = Mth.cos(stride) * 0.75F * walk;
			rightLeg.xRot = -Mth.cos(stride) * 0.75F * walk;
			body.y += Math.abs(Mth.sin(stride)) * 1.4F * walk + breath * 0.4F;
			body.zRot = Mth.cos(stride) * 0.05F * walk;
			leftArm.xRot = -Mth.cos(stride) * 0.5F * walk;
			rightArm.xRot = Mth.cos(stride) * 0.5F * walk;
			leftArm.zRot = -0.09F - breath * 0.02F;
			rightArm.zRot = 0.09F + breath * 0.02F;
		}

		float spin = age * (0.03F + 0.02F * state.phase) + state.windup * 1.5F;
		float radius = (floating ? 24 : 34) + 8 * state.windup;

		for (int i = 0; i < orbit.length; i++) {
			float angle = spin + i * Mth.HALF_PI;
			orbit[i].x += Mth.cos(angle) * radius;
			orbit[i].z += Mth.sin(angle) * radius;
			orbit[i].y += Mth.sin(age * 0.08F + i * 1.7F) * 5;
			orbit[i].yRot = -angle;
			orbit[i].zRot = Mth.sin(age * 0.05F + i) * 0.4F;
		}

		if (state.pose != null) {
			attack(state, state.pose);
		}

		if (state.collapse > 0) {
			float fall = ease(state.collapse);
			body.xRot += fall * 0.7F;
			body.y += fall * (floating ? 20 : 9);
			head.xRot += fall * 0.6F;
			leftArm.zRot -= fall * 0.7F;
			rightArm.zRot += fall * 0.7F;
			leftLeg.xRot -= fall * 0.9F;
			rightLeg.xRot += fall * 0.5F;
		}
	}

	/** {@code raise} goes 0 to 1 during the warning, {@code hit} 0 to 1 right after; {@code settle} brings everything back. */
	private void attack(BossRenderState state, Move.Pose pose) {
		float settle = ease(state.settle);
		float raise = ease(state.windup) * settle;
		float hit = ease(state.release) * settle;
		float shake = state.windup > 0.6F && state.release == 0 ? Mth.sin(state.ageInTicks * 2.5F) * 0.03F : 0;

		switch (pose) {
			case SLAM -> {
				float arms = Mth.lerp(hit, -2.75F * raise, -0.75F * settle);
				leftArm.xRot += arms;
				rightArm.xRot += arms;
				leftArm.zRot += 0.25F * raise * (1 - hit);
				rightArm.zRot -= 0.25F * raise * (1 - hit);
				body.xRot += Mth.lerp(hit, -0.22F * raise, 0.5F * settle);
				body.y += 5 * hit;
			}
			case THROW -> {
				rightArm.xRot += Mth.lerp(hit, -2.6F * raise, -1.0F * settle);
				body.yRot += Mth.lerp(hit, 0.45F * raise, -0.35F * settle);
				leftArm.xRot -= 0.6F * raise;
			}
			case SWEEP -> {
				leftArm.zRot -= Mth.lerp(hit, 1.3F * raise, 0.35F * settle);
				rightArm.zRot += Mth.lerp(hit, 1.3F * raise, 0.35F * settle);
				leftArm.xRot -= 0.9F * hit;
				rightArm.xRot -= 0.9F * hit;
				body.xRot += Mth.lerp(hit, -0.2F * raise, 0.25F * settle);
			}
			case CAST -> {
				leftArm.zRot -= 2.3F * raise;
				rightArm.zRot += 2.3F * raise;
				body.xRot -= 0.12F * raise;
				head.xRot -= 0.3F * raise;
			}
			case CHARGE -> {
				body.xRot += Mth.lerp(hit, -0.15F * raise, 0.75F * settle);
				leftArm.xRot += Mth.lerp(hit, 0.7F * raise, 1.0F * settle);
				rightArm.xRot += Mth.lerp(hit, 0.7F * raise, -1.3F * settle);
				head.xRot -= 0.5F * hit;
			}
			case ROAR -> {
				leftArm.zRot -= 0.9F * raise;
				rightArm.zRot += 0.9F * raise;
				body.xRot += Mth.lerp(hit, 0.35F * raise, -0.3F * settle);
				head.xRot += Mth.lerp(hit, 0.4F * raise, -0.7F * settle);
			}
		}

		body.zRot += shake;
	}
}
