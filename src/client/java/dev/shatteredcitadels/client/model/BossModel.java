package dev.shatteredcitadels.client.model;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.Move;
import dev.shatteredcitadels.boss.MoveSets;
import dev.shatteredcitadels.client.render.BossRenderState;

/**
 * Animates all five bosses, joint by joint. Every model has the same bones; bones a boss does not use are empty.
 * Layers of movement are added on top of each other: breathing, walking or floating, the attack, flinching, cloth.
 */
public final class BossModel extends EntityModel<BossRenderState> {
	private final ModelPart root;
	private final ModelPart hips;
	private final ModelPart chest;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart lArm;
	private final ModelPart lFore;
	private final ModelPart rArm;
	private final ModelPart rFore;
	private final ModelPart lLeg;
	private final ModelPart lShin;
	private final ModelPart rLeg;
	private final ModelPart rShin;
	private final ModelPart drape;
	private final ModelPart cape;
	private final ModelPart cape2;
	private final ModelPart[] orbit = new ModelPart[4];

	public BossModel(ModelPart root) {
		super(root);
		this.root = root;
		hips = root.getChild("hips");
		chest = hips.getChild("chest");
		head = chest.getChild("head");
		jaw = head.getChild("jaw");
		lArm = chest.getChild("l_arm");
		lFore = lArm.getChild("l_fore");
		rArm = chest.getChild("r_arm");
		rFore = rArm.getChild("r_fore");
		lLeg = root.getChild("l_leg");
		lShin = lLeg.getChild("l_shin");
		rLeg = root.getChild("r_leg");
		rShin = rLeg.getChild("r_shin");
		drape = hips.getChild("drape");
		cape = chest.getChild("cape");
		cape2 = cape.getChild("cape2");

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

	/** Starts fast and overshoots a little, like something heavy that has been swung. */
	private static float snap(float t) {
		float u = t - 1;
		return 1 + 2.3F * u * u * u + 1.3F * u * u;
	}

	@Override
	public void setupAnim(BossRenderState state) {
		super.setupAnim(state); // back to the rest pose
		float age = state.ageInTicks;
		float quick = 1 + 0.25F * (state.phase - 1);
		float breath = Mth.sin(age * 0.075F * quick);

		stance(state.kind, breath, age);
		look(state);

		if (state.kind.flying) {
			floating(state, age, breath);
		} else {
			walking(state);
		}

		orbits(state, age);

		if (state.pose != null) {
			attack(state, state.pose);
		}

		if (state.flinch > 0) {
			float hit = Mth.sin(state.flinch * Mth.PI) * 0.16F;
			chest.xRot -= hit;
			chest.yRot += hit * (state.ageInTicks % 40 < 20 ? 0.8F : -0.8F);
			head.xRot -= hit * 1.4F;
			lArm.zRot -= hit;
			rArm.zRot += hit;
		}

		if (state.collapse > 0) {
			collapse(state);
		}

		cloth(state, age);
	}

	// ---------------------------------------------------------------- at rest

	private void stance(BossKind kind, float breath, float age) {
		chest.y -= breath * 0.45F;
		chest.xRot += breath * 0.018F;
		head.xRot -= breath * 0.02F;
		jaw.xRot = 0.06F + 0.05F * breath;
		lArm.zRot = -0.12F - breath * 0.025F;
		rArm.zRot = 0.12F + breath * 0.025F;
		lArm.xRot = 0.08F;
		rArm.xRot = 0.08F;
		lFore.xRot = -0.42F - breath * 0.03F;
		rFore.xRot = -0.42F - breath * 0.03F;

		// Small, slow shifts of weight that never quite repeat.
		float sway = Mth.sin(age * 0.021F) + Mth.sin(age * 0.034F + 2);
		hips.zRot = sway * 0.012F;
		chest.yRot += Mth.sin(age * 0.027F) * 0.03F;

		switch (kind) {
			case BASTION_COLOSSUS -> chest.xRot += 0.14F;
			case CALDERA_FORGEMASTER -> {
				rArm.xRot -= 0.25F;
				rFore.xRot -= 0.35F;
				chest.xRot += 0.08F;
			}
			case WORLD_SHATTERER -> {
				lArm.zRot -= 0.16F;
				rArm.zRot += 0.16F;
				lFore.xRot += 0.5F;
				rFore.xRot += 0.5F;
				chest.xRot += 0.1F;
			}
			default -> {
			}
		}
	}

	private void look(BossRenderState state) {
		float yaw = Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD;
		float pitch = state.xRot * Mth.DEG_TO_RAD;

		if (state.kind == BossKind.ABYSSAL_MONOLITH) {
			// The eye slides over the face instead of turning.
			head.x += Mth.sin(yaw) * 3;
			head.y += Mth.clamp(pitch, -0.8F, 0.8F) * 3;
			head.zRot = state.ageInTicks * 0.02F;
			return;
		}

		chest.yRot += yaw * 0.35F;
		head.yRot += yaw * 0.65F;
		head.xRot += pitch * 0.6F - chest.xRot * 0.7F;
	}

	private void walking(BossRenderState state) {
		float step = state.walkAnimationPos * 0.45F;
		float walk = Mth.clamp(state.walkAnimationSpeed * 1.5F, 0, 1);
		float run = Mth.clamp(state.walkAnimationSpeed * 2 - 0.7F, 0, 1);
		float left = Mth.cos(step);
		float lift = Mth.sin(step);

		// The knee bends while the foot travels forward and is stretched when it carries the weight.
		lLeg.xRot = left * 0.72F * walk;
		rLeg.xRot = -left * 0.72F * walk;
		lShin.xRot = Math.max(0, lift) * 1.15F * walk + 0.06F;
		rShin.xRot = Math.max(0, -lift) * 1.15F * walk + 0.06F;
		lLeg.y -= Math.max(0, lift) * 2.4F * walk;
		rLeg.y -= Math.max(0, -lift) * 2.4F * walk;

		// Everything above sinks on each footfall, rolls over the standing leg and turns against the hips.
		float bounce = Mth.abs(Mth.sin(step + 0.4F));
		hips.y += (1 - bounce) * 2.2F * walk;
		hips.zRot += lift * 0.07F * walk;
		hips.yRot += left * 0.14F * walk;
		chest.yRot -= left * 0.3F * walk;
		chest.zRot -= lift * 0.06F * walk;
		chest.xRot += (0.08F + 0.22F * run) * walk;
		head.yRot += left * 0.12F * walk;
		head.zRot += lift * 0.05F * walk;
		lArm.xRot -= left * 0.62F * walk;
		rArm.xRot += left * 0.62F * walk;
		lFore.xRot -= Math.max(0, left) * 0.5F * walk;
		rFore.xRot -= Math.max(0, -left) * 0.5F * walk;
		hips.zRot -= state.lean * 0.1F;
	}

	private void floating(BossRenderState state, float age, float breath) {
		root.y += Mth.sin(age * 0.08F) * 1.6F;
		float forward = Mth.clamp(state.forward, -1, 1);
		float side = Mth.clamp(state.side, -1, 1);
		// Leans into its flight.
		hips.xRot += forward * 0.5F;
		hips.zRot += side * 0.45F;
		chest.xRot += forward * 0.12F;
		lLeg.xRot = 0.25F + forward * 0.5F + Mth.sin(age * 0.06F) * 0.08F;
		rLeg.xRot = 0.35F + forward * 0.5F + Mth.sin(age * 0.06F + 1) * 0.08F;
		lShin.xRot = 0.5F + Mth.sin(age * 0.07F) * 0.1F;
		rShin.xRot = 0.35F + Mth.sin(age * 0.07F + 1.4F) * 0.1F;
		lArm.xRot += forward * 0.5F + Mth.sin(age * 0.05F) * 0.1F;
		rArm.xRot += forward * 0.5F + Mth.sin(age * 0.05F + 2) * 0.1F;
		lArm.zRot -= 0.2F + breath * 0.06F;
		rArm.zRot += 0.2F + breath * 0.06F;

		if (state.kind == BossKind.ABYSSAL_MONOLITH) {
			// The parts are not attached to each other, so they drift.
			lArm.y += Mth.sin(age * 0.06F) * 2;
			rArm.y += Mth.sin(age * 0.06F + 1.8F) * 2;
			lFore.y += 1.5F + Mth.sin(age * 0.07F + 0.6F) * 1.8F;
			rFore.y += 1.5F + Mth.sin(age * 0.07F + 2.5F) * 1.8F;
			jaw.y -= 1 + Mth.sin(age * 0.05F) * 1.2F;
			jaw.yRot = Mth.sin(age * 0.023F) * 0.3F;
			hips.y += Mth.sin(age * 0.06F + 1) * 1.2F;
		}
	}

	private void orbits(BossRenderState state, float age) {
		float spin = age * (0.035F + 0.02F * state.phase) + state.windup * 1.8F;
		float radius = (state.kind.flying ? 25 : 36) + 9 * state.windup * state.settle - 30 * state.collapse;

		for (int i = 0; i < orbit.length; i++) {
			float angle = spin + i * Mth.HALF_PI;
			orbit[i].x += Mth.cos(angle) * radius;
			orbit[i].z += Mth.sin(angle) * radius;
			orbit[i].y += Mth.sin(age * 0.08F + i * 1.7F) * 6 + state.collapse * 30;
			orbit[i].yRot = -angle;
			orbit[i].zRot = Mth.sin(age * 0.05F + i) * 0.4F + state.release * state.settle * 1.2F;
			orbit[i].xRot = Mth.sin(age * 0.04F + i * 2) * 0.3F;
		}
	}

	private void cloth(BossRenderState state, float age) {
		float wind = Mth.clamp(state.kind.flying ? Math.abs(state.forward) + Math.abs(state.side) * 0.5F : state.walkAnimationSpeed, 0, 1.2F);
		float flutter = Mth.sin(age * (0.11F + wind * 0.25F));
		cape.xRot = 0.12F + wind * 0.75F + flutter * (0.05F + wind * 0.08F) - chest.xRot * 0.8F - hips.xRot * 0.6F;
		cape.zRot = Mth.sin(age * 0.05F) * 0.04F;
		cape2.xRot = 0.05F + wind * 0.3F + Mth.sin(age * (0.11F + wind * 0.25F) - 1.1F) * (0.09F + wind * 0.16F);
		drape.xRot = -0.05F + Math.min(lLeg.xRot, rLeg.xRot) * 0.75F - hips.xRot + flutter * 0.05F;
	}

	// ---------------------------------------------------------------- fighting

	/** {@code raise} goes 0 to 1 during the warning, {@code hit} 0 to 1 right after; {@code settle} brings everything back. */
	private void attack(BossRenderState state, Move.Pose pose) {
		float settle = ease(state.settle);
		float raise = ease(state.windup) * settle;
		float hit = Math.min(1.12F, state.release <= 0 ? 0 : snap(state.release)) * settle;
		float before = raise * (1 - Math.min(1, hit));
		float tremble = state.windup > 0.55F && state.release == 0 ? Mth.sin(state.ageInTicks * 2.7F) * 0.025F : 0;
		chest.zRot += tremble;
		head.zRot += tremble * 1.5F;

		switch (pose) {
			case SLAM -> {
				arms(-2.9F * before - 0.95F * hit, 0.3F * before - 0.1F * hit, -0.75F * before + 0.35F * hit);
				chest.xRot += -0.45F * before + 0.62F * hit;
				hips.xRot += -0.12F * before + 0.2F * hit;
				crouch(1.5F * before + 6 * hit);
				head.xRot += -0.35F * before + 0.1F * hit;
				jaw.xRot += 0.5F * hit + 0.3F * before;
			}
			case THROW -> {
				rArm.xRot += -2.7F * before - 1.2F * hit;
				rFore.xRot += -0.9F * before + 0.5F * hit;
				chest.yRot += 0.65F * before - 0.6F * hit;
				chest.xRot += -0.2F * before + 0.3F * hit;
				lArm.xRot += -0.9F * before + 0.7F * hit;
				lArm.zRot -= 0.5F * raise;
				lunge(0.5F * hit);
				jaw.xRot += 0.4F * hit;
			}
			case SWEEP -> {
				lArm.zRot -= 1.35F * before + 0.3F * hit;
				rArm.zRot += 1.35F * before + 0.3F * hit;
				lArm.xRot -= 1.35F * hit;
				rArm.xRot -= 1.35F * hit;
				chest.xRot += -0.35F * before + 0.3F * hit;
				head.xRot += -0.3F * before + 0.1F * hit;
				jaw.xRot += 0.9F * hit;
				chest.yRot += Mth.sin(state.ageInTicks * 0.25F) * 0.16F * hit;
				crouch(3 * hit);
			}
			case CAST -> {
				float wave = Mth.sin(state.ageInTicks * 0.22F) * 0.12F * raise;
				lArm.zRot -= 2.25F * raise + wave;
				rArm.zRot += 2.25F * raise + wave;
				lArm.xRot -= 0.35F * raise;
				rArm.xRot -= 0.35F * raise;
				lFore.xRot += 0.2F * raise;
				rFore.xRot += 0.2F * raise;
				chest.xRot -= 0.22F * raise;
				head.xRot -= 0.4F * before - 0.15F * hit;
				jaw.xRot += 0.5F * raise;
				hips.y -= state.kind.flying ? 4 * raise : 0;
			}
			case CHARGE -> {
				// Scrapes the ground with one foot, then throws its whole weight forward.
				float scrape = Mth.sin(state.ageInTicks * 0.55F);
				rLeg.xRot += scrape * 0.5F * before;
				rShin.xRot += Math.max(0, scrape) * 0.6F * before;
				chest.xRot += 0.4F * before + 0.75F * hit;
				head.xRot -= 0.3F * before + 0.55F * hit;
				lArm.xRot += 0.8F * before - 1.1F * hit;
				rArm.xRot += 0.8F * before + 0.9F * hit;
				lFore.xRot -= 0.9F * raise;
				chest.yRot += 0.45F * hit;
				crouch(4 * raise);
				jaw.xRot += 0.5F * raise;
			}
			case ROAR, ENRAGE -> {
				float power = pose == Move.Pose.ENRAGE ? 1.25F : 1;
				float shake = Mth.sin(state.ageInTicks * 1.9F) * 0.05F * hit * power;
				lArm.zRot -= (0.35F * before + 1.15F * hit) * power;
				rArm.zRot += (0.35F * before + 1.15F * hit) * power;
				lArm.xRot += -0.7F * before + 0.45F * hit;
				rArm.xRot += -0.7F * before + 0.45F * hit;
				lFore.xRot -= 1.1F * before + 0.3F * hit;
				rFore.xRot -= 1.1F * before + 0.3F * hit;
				chest.xRot += 0.55F * before - 0.45F * hit * power + shake;
				head.xRot += 0.5F * before - 0.65F * hit + shake;
				head.zRot += shake * 1.5F;
				jaw.xRot += 1.0F * hit;
				crouch(5 * before);
			}
			case LEAP -> leap(state, raise, settle);
			case SWIPE -> swings(state, settle);
			case SPIN -> {
				float turning = state.release > 0 ? (state.moveTime - 18) * 0.75F * settle : -0.9F * before;
				hips.yRot -= turning;
				rArm.xRot += -1.5F * raise;
				rArm.zRot += 1.35F * raise;
				rFore.xRot += 0.35F * raise;
				lArm.zRot -= 1.2F * raise;
				lArm.xRot -= 0.4F * raise;
				chest.zRot += 0.12F * raise;
				chest.xRot += 0.18F * raise;
				head.yRot *= 0.3F;
				crouch(3 * raise);
			}
			case DIVE -> {
				lArm.xRot += -1.0F * before + 1.3F * hit;
				rArm.xRot += -1.0F * before + 1.3F * hit;
				lArm.zRot -= 0.8F * before;
				rArm.zRot += 0.8F * before;
				hips.xRot += -0.4F * before + 1.15F * hit;
				head.xRot -= 0.9F * hit;
				hips.yRot += state.release > 0 ? (state.moveTime - 20) * 0.45F * Mth.clamp((38 - state.moveTime) / 6, 0, 1) : 0;
			}
			case EMERGE -> emerge(state);
		}
	}

	private void leap(BossRenderState state, float raise, float settle) {
		if (state.kind.flying) {
			// Folds up in the air, then drops like a pillar.
			float fold = raise;
			arms(-0.6F * fold, -0.1F * fold, -1.1F * fold);
			hips.yRot += state.windup * settle * Mth.TWO_PI;
			jaw.y -= 4 * fold;
			chest.y -= 2 * fold;
			return;
		}

		float air = state.airborne;

		if (state.release <= 0) {
			crouch(9 * raise);
			chest.xRot += 0.5F * raise;
			arms(0.9F * raise, 0.15F * raise, -0.3F * raise);
			return;
		}

		float land = (1 - air) * settle;
		arms(-2.6F * air - 0.9F * land, 0.35F * air, -0.5F * air + 0.2F * land);
		chest.xRot += -0.3F * air + 0.6F * land;
		lLeg.xRot += -0.9F * air;
		rLeg.xRot += 0.35F * air;
		lShin.xRot += 1.3F * air;
		rShin.xRot += 0.9F * air;
		jaw.xRot += 0.8F * air;
		crouch(8 * land);
	}

	/** Left, right, left ... each swing pulls the whole body around. */
	private void swings(BossRenderState state, float settle) {
		float time = state.moveTime - state.moveWindup;
		int swing = Math.max(0, Mth.floor(time / MoveSets.SWING_TICKS));
		float into = time < 0 ? 1 + time / Math.max(1, state.moveWindup) : (time - swing * MoveSets.SWING_TICKS) / MoveSets.SWING_TICKS;
		float cut = time < 0 ? 0 : snap(Mth.clamp(into * 3.2F, 0, 1));
		float back = time < 0 ? ease(Mth.clamp(into, 0, 1)) : ease(Mth.clamp((into - 0.45F) / 0.55F, 0, 1));
		// -1 is fully wound up to one side, +1 is swung through to the other.
		float side = swing % 2 == 0 ? 1 : -1;
		float sweep = time < 0 ? -back : Mth.lerp(back, -1 + 2 * cut, 1);
		sweep *= settle;
		chest.yRot += sweep * 0.85F * side;
		hips.yRot += sweep * 0.3F * side;
		head.yRot -= sweep * 0.7F * side;
		ModelPart arm = side > 0 ? rArm : lArm;
		ModelPart fore = side > 0 ? rFore : lFore;
		ModelPart other = side > 0 ? lArm : rArm;
		arm.xRot -= 1.45F * settle;
		arm.zRot += side * (0.9F - 0.9F * sweep) * settle;
		arm.yRot += side * -0.5F * sweep;
		fore.xRot += 0.35F * settle;
		other.xRot += 0.5F * settle;
		chest.xRot += 0.25F * settle;
		jaw.xRot += 0.35F * settle;
		lunge(0.45F * settle);
	}

	/** Digs itself out: first one hand, then the other, then it stands up. */
	private void emerge(BossRenderState state) {
		float up = ease(Mth.clamp(state.moveTime / 40, 0, 1));
		float strain = Mth.sin(up * Mth.PI);
		root.y += (1 - up) * (state.kind.flying ? 30 : 62);
		lArm.xRot -= 2.3F * Mth.clamp(1.6F - up * 2, 0, 1) + strain * 0.5F;
		rArm.xRot -= 2.3F * Mth.clamp(1.9F - up * 2, 0, 1) + strain * 0.5F;
		chest.xRot += strain * 0.55F;
		chest.yRot += Mth.sin(state.moveTime * 0.45F) * 0.14F * strain;
		head.xRot += (1 - up) * 0.7F - Mth.clamp((state.moveTime - 38) / 8, 0, 1) * state.settle * 0.6F;
		jaw.xRot += Mth.clamp((state.moveTime - 36) / 6, 0, 1) * state.settle * 0.9F;
	}

	/** Every boss has its own way to end: the heavy ones fall to their knees, the floating ones drop and break up. */
	private void collapse(BossRenderState state) {
		float knees = ease(Mth.clamp(state.collapse * 2.4F, 0, 1));
		float fall = ease(Mth.clamp(state.collapse * 1.9F - 0.8F, 0, 1));
		head.xRot += 0.5F * knees + 0.4F * fall;
		jaw.xRot += 0.5F * knees;

		if (state.kind.flying) {
			hips.y += 6 * knees + 22 * fall;
			hips.zRot += 0.5F * knees + 0.7F * fall;
			hips.xRot += 0.6F * fall;
			lArm.zRot -= 0.5F * knees + 0.9F * fall;
			rArm.zRot += 0.3F * knees + 1.2F * fall;

			if (state.kind == BossKind.ABYSSAL_MONOLITH) {
				lArm.y += 26 * fall;
				rArm.y += 20 * fall;
				lArm.x += 12 * fall;
				rArm.x -= 9 * fall;
				jaw.x += 9 * fall;
				jaw.zRot += 1.4F * fall;
			}

			return;
		}

		crouch(17 * knees);
		lLeg.xRot -= 0.5F * knees;
		rLeg.xRot -= 0.35F * knees;
		lShin.xRot += 1.35F * knees;
		rShin.xRot += 1.2F * knees;
		chest.xRot += 0.35F * knees + 0.75F * fall;
		chest.zRot += 0.12F * knees + 0.2F * fall;
		arms(0.2F * knees - 0.5F * fall, -0.12F * knees, 0.35F * knees);
	}

	// ---------------------------------------------------------------- helpers

	/** Both arms alike: forward swing, spread, and bend of the elbow. */
	private void arms(float swing, float spread, float elbow) {
		lArm.xRot += swing;
		rArm.xRot += swing;
		lArm.zRot += spread;
		rArm.zRot -= spread;
		lFore.xRot += elbow;
		rFore.xRot += elbow;
	}

	/** Lowers the body and bends the knees so that the feet stay on the ground. */
	private void crouch(float depth) {
		hips.y += depth;
		lLeg.y += depth * 0.55F;
		rLeg.y += depth * 0.55F;
		lLeg.xRot -= depth * 0.075F;
		rLeg.xRot -= depth * 0.055F;
		lShin.xRot += depth * 0.13F;
		rShin.xRot += depth * 0.11F;
	}

	private void lunge(float amount) {
		lLeg.xRot -= 0.6F * amount;
		rLeg.xRot += 0.7F * amount;
		lShin.xRot += 0.5F * amount;
		hips.y += 3 * amount;
	}
}
