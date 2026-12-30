package dev.shatteredcitadels.boss;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.Assault.Harm;
import dev.shatteredcitadels.boss.Move.Pose;

/** The attacks of all five citadel bosses. Every attack shows where it will land before it does. */
public final class MoveSets {
	/** Length of one swing in a chain. The model uses it too. */
	public static final int SWING_TICKS = 14;

	private static final Map<BossKind, List<Move>> ALL = new EnumMap<>(BossKind.class);

	static {
		ALL.put(BossKind.BASTION_COLOSSUS, List.of(
				new Move("siege_slam", Pose.SLAM, 22, 64, 5, 0, 18, 1, MoveSets::siegeSlam),
				new Move("backhand", Pose.SWIPE, 12, 40, 4, 0, 8, 1, (boss, level, target, t) -> swipes(boss, level, target, t, 12, 2)),
				new Move("leap_crush", Pose.LEAP, 16, 64, 4, 8, 34, 1, MoveSets::leapCrush),
				new Move("boulder", Pose.THROW, 20, 44, 3, 8, 48, 1, MoveSets::boulders),
				new Move("ram", Pose.CHARGE, 24, 52, 3, 7, 40, 1, MoveSets::ram),
				new Move("fissures", Pose.SLAM, 28, 72, 4, 0, 40, 2, (boss, level, target, t) -> fissures(boss, level, target, t, 5, 28))));
		ALL.put(BossKind.CALDERA_FORGEMASTER, List.of(
				new Move("hammer_spin", Pose.SPIN, 18, 84, 3, 0, 20, 1, MoveSets::hammerSpin),
				new Move("hammer", Pose.SLAM, 20, 44, 4, 0, 9, 1, MoveSets::hammer),
				new Move("mortar", Pose.THROW, 20, 62, 4, 7, 48, 1, MoveSets::mortar),
				new Move("furnace_breath", Pose.SWEEP, 18, 60, 3, 0, 14, 1, MoveSets::furnaceBreath),
				new Move("eruptions", Pose.ROAR, 24, 100, 4, 0, 48, 2, MoveSets::eruptions)));
		ALL.put(BossKind.STORM_HERALD, List.of(
				new Move("sky_judgement", Pose.CAST, 12, 76, 5, 0, 48, 1, MoveSets::skyJudgement),
				new Move("blink_strike", Pose.SWEEP, 16, 40, 4, 0, 48, 1, MoveSets::blinkStrike),
				new Move("tempest_dive", Pose.DIVE, 20, 48, 4, 4, 48, 1, MoveSets::tempestDive),
				new Move("gale", Pose.ROAR, 16, 46, 2, 0, 14, 1, MoveSets::gale),
				new Move("storm_wheel", Pose.CAST, 24, 130, 3, 0, 40, 2, MoveSets::stormWheel)));
		ALL.put(BossKind.ABYSSAL_MONOLITH, List.of(
				new Move("void_gaze", Pose.CAST, 26, 96, 4, 0, 48, 1, MoveSets::voidGaze),
				new Move("monolith_crash", Pose.LEAP, 24, 66, 4, 0, 40, 1, MoveSets::monolithCrash),
				new Move("void_orbs", Pose.THROW, 14, 50, 4, 5, 48, 1, MoveSets::voidOrbs),
				new Move("gravity_well", Pose.ROAR, 20, 86, 3, 0, 30, 1, MoveSets::gravityWell),
				new Move("collapse", Pose.SLAM, 10, 84, 4, 0, 48, 2, MoveSets::collapse),
				new Move("call_the_deep", Pose.CAST, 26, 50, 2, 0, 48, 2, MoveSets::callTheDeep)));
		ALL.put(BossKind.WORLD_SHATTERER, List.of(
				new Move("blade_dance", Pose.SWIPE, 12, 66, 5, 0, 16, 1, (boss, level, target, t) -> swipes(boss, level, target, t, 12, 4)),
				new Move("leap_crush", Pose.LEAP, 16, 64, 4, 8, 40, 1, MoveSets::leapCrush),
				new Move("siege_slam", Pose.SLAM, 20, 64, 4, 0, 18, 1, MoveSets::siegeSlam),
				new Move("ram", Pose.CHARGE, 20, 48, 3, 7, 40, 1, MoveSets::ram),
				new Move("meteors", Pose.CAST, 20, 100, 4, 0, 48, 1, MoveSets::meteors),
				new Move("sky_judgement", Pose.CAST, 12, 76, 3, 0, 48, 1, MoveSets::skyJudgement),
				new Move("void_gaze", Pose.ROAR, 26, 96, 3, 0, 48, 2, MoveSets::voidGaze),
				new Move("worldbreak", Pose.SLAM, 30, 80, 4, 0, 48, 2, (boss, level, target, t) -> fissures(boss, level, target, t, 10, 34)),
				new Move("collapse", Pose.SLAM, 10, 84, 3, 0, 48, 3, MoveSets::collapse)));
	}

	/** Not chosen by the boss: they play when it appears and when it changes phase. */
	static final Move EMERGE = new Move("emerge", Pose.EMERGE, 40, 56, 0, 0, 0, 1, (boss, level, target, t) -> {
	});
	static final Move ENRAGE = new Move("enrage", Pose.ENRAGE, 22, 46, 0, 0, 0, 1, MoveSets::enrage);

	private MoveSets() {
	}

	public static List<Move> of(BossKind kind) {
		return ALL.get(kind);
	}

	// ---------------------------------------------------------------- Bastion Colossus

	/** One ring per phase, each to be jumped over. */
	private static void siegeSlam(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 1) {
			boss.mark = boss.position();
			Assault.sound(level, boss.position(), SoundEvents.WARDEN_ROAR, 2, 0.7F);
		}

		if (t < 22) {
			if (t % 4 == 0) {
				Assault.warnCircle(level, boss.position(), 4, ParticleTypes.CLOUD);
			}

			return;
		}

		if (t == 22) {
			boss.mark = boss.position();
			Assault.sound(level, boss.mark, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5F);
			Assault.sound(level, boss.mark, SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.5F);
			Assault.particles(level, ParticleTypes.EXPLOSION, boss.mark, 6, 1.5, 0);
			Assault.burst(level, boss, boss.mark, 4.5, 14, Harm.HIT, 1.1);
		}

		for (int ring = 0; ring < boss.phase(); ring++) {
			double radius = 2.5 + (t - 22 - ring * 12) * 0.62;

			if (radius >= 2.5 && radius < 21) {
				Assault.shockwave(level, boss, boss.mark, radius, 9, boss.home());
			}
		}
	}

	/** Jumps onto the spot where the target will be. */
	private static void leapCrush(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t < 16) {
			boss.mark = target.position();
			boss.angle = 0;
			boss.face(target.position());
		} else if (t == 16) {
			Vec3 way = aimAhead(target).subtract(boss.position());
			double distance = Math.min(30, way.horizontalDistance());
			Vec3 flat = Assault.flat(way).scale(distance / 20);
			boss.setDeltaMovement(flat.x, 0.98, flat.z);
			boss.needsSync = true;
			boss.aim = flat;
			boss.mark = boss.position().add(Assault.flat(way).scale(distance));
			Assault.sound(level, boss.position(), SoundEvents.WARDEN_ROAR, 2, 1);
			Assault.particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, boss.position(), 25, 1.5, 0.05);
			Destruction.crater(level, boss.position().add(0, -0.6, 0), 2, boss.home());
		} else if (boss.angle == 0) {
			boss.setDeltaMovement(boss.aim.x, boss.getDeltaMovement().y, boss.aim.z);

			if (t % 3 == 0) {
				Assault.warnCircle(level, boss.mark, 4.5, ParticleTypes.CLOUD);
			}

			if (t > 20 && (boss.onGround() || t > 52)) {
				boss.angle = t;
				boss.mark = boss.position();
				boss.setDeltaMovement(Vec3.ZERO);
				Assault.burst(level, boss, boss.mark, 5, 17, Harm.HIT, 1.2);
				Assault.sound(level, boss.mark, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5F);
				Assault.particles(level, ParticleTypes.EXPLOSION, boss.mark, 8, 2, 0);
				Destruction.crater(level, boss.mark.add(0, -0.4, 0), 3.4, boss.home());
			}
		} else {
			double radius = 3 + (t - boss.angle) * 0.7;

			if (radius < 13) {
				Assault.shockwave(level, boss, boss.mark, radius, 8, boss.home());
			}
		}
	}

	/** A chain of wide swings with a step forward before each. */
	private static void swipes(CitadelBoss boss, ServerLevel level, LivingEntity target, int t, int windup, int count) {
		int swing = (t - windup) / SWING_TICKS;
		int into = Math.floorMod(t - windup, SWING_TICKS);

		if (swing >= count) {
			return;
		}

		if (into > 6 || t < windup) {
			boss.face(target.position());
			boss.aim = Assault.flat(target.position().subtract(boss.position()));

			if (into == SWING_TICKS - 4 && boss.distanceTo(target) > boss.getBbWidth() * 0.5 + 2) {
				boss.setDeltaMovement(boss.aim.x * 0.95, 0.12, boss.aim.z * 0.95);
				boss.needsSync = true;
			}
		}

		if (t >= windup && into == 0) {
			double reach = boss.getBbWidth() * 0.5 + 5;
			Assault.sound(level, boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.45F);

			for (int i = -5; i <= 5; i++) {
				Vec3 at = boss.position().add(boss.aim.yRot(i * 0.24F).scale(reach - 1)).add(0, 1.4 + i * 0.12 * (swing % 2 == 0 ? 1 : -1), 0);
				Assault.particles(level, ParticleTypes.SWEEP_ATTACK, at, 1, 0.1, 0);
				Destruction.breakBlock(level, BlockPos.containing(at), boss.home());
				Destruction.breakBlock(level, BlockPos.containing(at).above(), boss.home());
			}

			for (LivingEntity victim : Assault.victims(level, boss.position().add(0, 2, 0), reach, 4)) {
				Vec3 way = victim.position().subtract(boss.position());

				if (way.horizontalDistance() < reach && Assault.flat(way).dot(boss.aim) > 0.1 && Assault.strike(level, boss, victim, 12, Harm.HIT)) {
					Assault.shove(victim, Assault.flat(way).scale(0.9).add(0, 0.35, 0));
				}
			}
		}
	}

	private static void enrage(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 22) {
			Assault.sound(level, boss.position(), boss.kind() == BossKind.STORM_HERALD ? SoundEvents.LIGHTNING_BOLT_THUNDER : SoundEvents.ENDER_DRAGON_GROWL, 3, 0.6F);
			Assault.particles(level, ParticleTypes.EXPLOSION, boss.position().add(0, 2, 0), 8, 2, 0);
			Assault.burst(level, boss, boss.position(), 8, 4, Harm.HIT, 1.5);
		}
	}

	private static void boulders(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 20 && (t - 20) % 7 == 0 && (t - 20) / 7 < boss.phase()) {
			boss.lob(level, BossProjectile.Kind.BOULDER, boss.handPosition(), aimAhead(target), 13);
			Assault.sound(level, boss.position(), SoundEvents.RAVAGER_ATTACK, 2, 0.6F);
		}
	}

	/** Runs in the direction the target had when the charge began, through whatever is in the way. */
	private static void ram(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t < 24) {
			boss.aim = Assault.flat(target.position().subtract(boss.position()));
			Assault.line(level, boss.position().add(0, 0.4, 0), boss.position().add(boss.aim.scale(14)).add(0, 0.4, 0), 1.2, ParticleTypes.SMOKE);
			return;
		}

		if (t == 24) {
			Assault.sound(level, boss.position(), SoundEvents.RAVAGER_ROAR, 2.5F, 0.6F);
		}

		if (t < 46) {
			boss.setDeltaMovement(boss.aim.x * 0.85, Math.min(0, boss.getDeltaMovement().y), boss.aim.z * 0.85);
			boss.face(boss.position().add(boss.aim));
			Vec3 front = boss.position().add(boss.aim.scale(boss.getBbWidth() * 0.6));
			int half = Mth.ceil(boss.getBbWidth() / 2);

			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(front).offset(-half, 0, -half), BlockPos.containing(front).offset(half, (int) boss.getBbHeight(), half))) {
				Destruction.breakBlock(level, pos.immutable(), boss.home());
			}

			for (LivingEntity victim : Assault.victims(level, front.add(0, 2, 0), 2.6, 3)) {
				if (Assault.strike(level, boss, victim, 15, Harm.HIT)) {
					Assault.shove(victim, boss.aim.scale(1.5).add(0, 0.6, 0));
				}
			}
		}
	}

	/** Cracks race outwards over the floor. The first one always runs at the target. */
	private static void fissures(CitadelBoss boss, ServerLevel level, LivingEntity target, int t, int count, int windup) {
		if (t == 1) {
			boss.mark = boss.position();
			Vec3 to = target.position().subtract(boss.position());
			boss.angle = Math.atan2(to.z, to.x);
		}

		double length = 26;

		for (int i = 0; i < count; i++) {
			double angle = boss.angle + i * Mth.TWO_PI / count;
			Vec3 along = new Vec3(Math.cos(angle), 0, Math.sin(angle));

			if (t < windup) {
				if (t % 6 == 0) {
					Assault.line(level, boss.mark.add(0, 0.2, 0), boss.mark.add(along.scale(length)).add(0, 0.2, 0), 1.6, ParticleTypes.CRIT);
				}

				continue;
			}

			double reached = 2 + (t - windup) * 0.9;

			if (reached > length) {
				continue;
			}

			Vec3 at = Assault.ground(level, boss.mark.x + along.x * reached, boss.mark.z + along.z * reached, boss.mark.y);

			if (at == null) {
				continue;
			}

			Assault.particles(level, ParticleTypes.LAVA, at, 2, 0.4, 0);
			Assault.particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 1, 0.4, 0.02);

			for (int depth = 1; depth <= 2 + boss.phase() / 3; depth++) {
				Destruction.breakBlock(level, BlockPos.containing(at).below(depth), boss.home());
			}

			for (LivingEntity victim : Assault.victims(level, at, 1.5, 2)) {
				if (Assault.strike(level, boss, victim, 12, Harm.HIT)) {
					Assault.shove(victim, new Vec3(0, 0.8, 0));
				}
			}
		}

		if (t == windup) {
			Assault.sound(level, boss.mark, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.4F);
		}
	}

	// ---------------------------------------------------------------- Caldera Forgemaster

	private static void hammer(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t < 20) {
			boss.mark = boss.position().add(Assault.flat(target.position().subtract(boss.position())).scale(4));

			if (t % 4 == 0) {
				Assault.warnCircle(level, boss.mark, 3.5, ParticleTypes.FLAME);
			}
		} else if (t == 20) {
			Assault.eruption(level, boss, boss.mark, 3, 16, boss.home());
			Assault.sound(level, boss.mark, SoundEvents.ANVIL_LAND, 3, 0.5F);
		} else if (boss.phase() > 1 && t < 40) {
			Assault.shockwave(level, boss, boss.mark, 3 + (t - 20) * 0.6, 8, boss.home());
		}
	}

	/** Whirls after the target with the hammer held out. */
	private static void hammerSpin(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t < 18) {
			if (t % 4 == 0) {
				Assault.warnCircle(level, boss.position(), 6, ParticleTypes.FLAME);
			}

			return;
		}

		if (t > 72) {
			return;
		}

		Vec3 way = Assault.flat(target.position().subtract(boss.position())).scale(0.26 + 0.03 * boss.phase());
		Vec3 motion = boss.getDeltaMovement();
		boss.setDeltaMovement(Mth.lerp(0.2, motion.x, way.x), motion.y, Mth.lerp(0.2, motion.z, way.z));
		double angle = t * 0.75;
		Vec3 hammer = boss.position().add(Math.cos(angle) * 5, 1.6, Math.sin(angle) * 5);
		Assault.particles(level, ParticleTypes.FLAME, hammer, 10, 0.5, 0.05);
		Assault.particles(level, ParticleTypes.LAVA, hammer, 1, 0.3, 0);

		if (t % 3 == 0) {
			Destruction.crater(level, hammer, 1.6, boss.home());
		}

		if (t % 8 == 0) {
			Assault.sound(level, boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4F);
			Assault.burst(level, boss, boss.position().add(0, 1.5, 0), 5.6, 13, Harm.FIRE, 1.0);
		}
	}

	private static void mortar(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		int every = 9 - boss.phase() * 2;

		if (t >= 20 && t < 56 && t % every == 0) {
			var random = level.getRandom();
			Vec3 aim = aimAhead(target).add((random.nextDouble() - 0.5) * 7, 0, (random.nextDouble() - 0.5) * 7);
			boss.lob(level, BossProjectile.Kind.MAGMA_SHELL, boss.position().add(0, boss.getBbHeight() + 1, 0), aim, 11);
			Assault.sound(level, boss.position(), SoundEvents.FIRECHARGE_USE, 2, 0.6F);
		}
	}

	private static void furnaceBreath(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		Vec3 wanted = Assault.flat(target.position().subtract(boss.position()));

		if (t == 1) {
			boss.aim = wanted;
			Assault.sound(level, boss.position(), SoundEvents.BLAZE_AMBIENT, 2, 0.5F);
		}

		// Turns slowly, so running around it works.
		boss.aim = Assault.flat(boss.aim.lerp(wanted, 0.07));
		boss.face(boss.position().add(boss.aim));

		if (t < 18 || t > 52) {
			return;
		}

		Vec3 mouth = boss.position().add(0, boss.getBbHeight() * 0.45, 0).add(boss.aim.scale(boss.getBbWidth() * 0.6));
		var random = level.getRandom();

		for (int i = 0; i < 14; i++) {
			double spread = (random.nextDouble() - 0.5) * 0.9;
			Vec3 way = boss.aim.yRot((float) spread);
			level.sendParticles(ParticleTypes.FLAME, true, false, mouth.x, mouth.y, mouth.z, 0, way.x, -0.12, way.z, 0.75);
		}

		if (t % 5 == 0) {
			Assault.sound(level, mouth, SoundEvents.BLAZE_SHOOT, 1.2F, 0.6F);

			for (LivingEntity victim : Assault.victims(level, boss.position(), 11, 5)) {
				if (Assault.flat(victim.position().subtract(boss.position())).dot(boss.aim) > 0.86) {
					victim.invulnerableTime = 0;
					Assault.strike(level, boss, victim, 4, Harm.FIRE);
				}
			}
		}
	}

	private static void eruptions(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 10 && t <= 70 && t % 15 == 10) {
			markAndStrike(boss, level, target, 2 + boss.phase(), 24, 2.6, ParticleTypes.FLAME, at -> Assault.eruption(level, boss, at, 2.4, 13, boss.home()));
		}
	}

	// ---------------------------------------------------------------- Storm Herald

	private static void skyJudgement(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 12 && t <= 54 && t % 11 == 1) {
			markAndStrike(boss, level, target, 1 + boss.phase(), 20, 2.2, ParticleTypes.ELECTRIC_SPARK, at -> Assault.lightning(level, boss, at, 12, boss.home()));
		}
	}

	private static void blinkStrike(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 8) {
			Vec3 behind = target.position().subtract(Assault.flat(target.getLookAngle()).scale(3.5));
			Vec3 spot = Assault.ground(level, behind.x, behind.z, target.getY());
			boss.blinkTo(level, spot == null ? target.position() : spot);
			boss.face(target.position());
		} else if (t > 8 && t < 22 && t % 3 == 0) {
			Assault.warnCircle(level, boss.position(), 4.5, ParticleTypes.ELECTRIC_SPARK);
		} else if (t == 22) {
			Assault.burst(level, boss, boss.position().add(0, 1, 0), 5, 14, Harm.LIGHTNING, 1.0);
			Assault.particles(level, ParticleTypes.ELECTRIC_SPARK, boss.position().add(0, 1, 0), 90, 2.2, 0.8);
			Assault.sound(level, boss.position(), SoundEvents.TRIDENT_THUNDER.value(), 2, 1.2F);
			Destruction.crater(level, boss.position().add(0, -0.5, 0), 2.6, boss.home());
		} else if (t == 34 && boss.phase() == 3) {
			boss.blinkTo(level, Vec3.atBottomCenterOf(boss.home().offset(level.getRandom().nextInt(21) - 10, 5, level.getRandom().nextInt(21) - 10)));
		}
	}

	/** Climbs, then shoots straight through the target. */
	private static void tempestDive(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t < 20) {
			boss.setDeltaMovement(boss.getDeltaMovement().scale(0.8).add(0, t < 12 ? 0.07 : 0, 0));
			boss.aim = target.getBoundingBox().getCenter().subtract(boss.position().add(0, 1.5, 0)).normalize();
			boss.face(target.position());

			if (t % 3 == 0) {
				Assault.line(level, boss.position().add(0, 1.5, 0), boss.position().add(0, 1.5, 0).add(boss.aim.scale(26)), 1.6, ParticleTypes.ELECTRIC_SPARK);
			}
		} else if (t < 36) {
			if (t == 20) {
				Assault.sound(level, boss.position(), SoundEvents.TRIDENT_RIPTIDE_3.value(), 3, 0.7F);
			}

			boolean low = boss.getY() < boss.home().getY() + 0.5;
			boss.setDeltaMovement(boss.aim.x * 1.5, low ? Math.max(0, boss.aim.y) : boss.aim.y * 1.5, boss.aim.z * 1.5);
			Assault.particles(level, ParticleTypes.ELECTRIC_SPARK, boss.position().add(0, 1.5, 0), 14, 0.7, 0.2);

			for (LivingEntity victim : Assault.victims(level, boss.position().add(0, 1.5, 0), 2.4, 3)) {
				if (Assault.strike(level, boss, victim, 14, Harm.LIGHTNING)) {
					Assault.shove(victim, Assault.flat(boss.aim).scale(1.1).add(0, 0.6, 0));
				}
			}

			if (t % 4 == 0 && boss.phase() > 1) {
				Vec3 trail = Assault.ground(level, boss.getX(), boss.getZ(), boss.getY());

				if (trail != null) {
					boss.schedule.in(12, () -> Assault.lightning(level, boss, trail, 10, boss.home()));
				}
			}
		} else {
			boss.setDeltaMovement(boss.getDeltaMovement().scale(0.75).add(0, 0.03, 0));
		}
	}

	private static void gale(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 16) {
			Assault.sound(level, boss.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 3, 0.5F);
		}

		if (t >= 16 && t < 40) {
			Assault.particles(level, ParticleTypes.GUST, boss.position().add(0, 1, 0), 3, 4, 0);

			for (LivingEntity victim : Assault.victims(level, boss.position(), 16, 8)) {
				Assault.shove(victim, Assault.flat(victim.position().subtract(boss.position())).scale(0.2).add(0, 0.045, 0));
			}
		}
	}

	/** Four arms of lightning turn around the arena. */
	private static void stormWheel(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 1) {
			boss.mark = Vec3.atBottomCenterOf(boss.home());
			boss.angle = level.getRandom().nextDouble() * Mth.TWO_PI;
			boss.blinkTo(level, boss.mark.add(0, 4, 0));
			Assault.sound(level, boss.mark, SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 1.4F);
		}

		boolean live = t > 24;

		if (live) {
			boss.angle += 0.019 + 0.004 * boss.phase();
		}

		for (int arm = 0; arm < 4; arm++) {
			double angle = boss.angle + arm * Mth.HALF_PI;
			Vec3 from = boss.mark.add(Math.cos(angle) * 4, 0.6, Math.sin(angle) * 4);
			Vec3 to = boss.mark.add(Math.cos(angle) * 21, 0.6, Math.sin(angle) * 21);

			if (t % 2 == 0) {
				Assault.line(level, from, to, live ? 0.8 : 2.2, live ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD);
			}

			if (live) {
				for (LivingEntity victim : Assault.victims(level, boss.mark, 22, 3)) {
					if (victim.getBoundingBox().inflate(0.35).clip(from, to).isPresent()) {
						Assault.strike(level, boss, victim, 9, Harm.LIGHTNING);
					}
				}

				if (t % 6 == 0) {
					double r = 5 + level.getRandom().nextDouble() * 16;
					Destruction.breakBlock(level, BlockPos.containing(boss.mark.x + Math.cos(angle) * r, boss.mark.y - 0.5, boss.mark.z + Math.sin(angle) * r), boss.home());
				}
			}
		}
	}

	// ---------------------------------------------------------------- Abyssal Monolith

	/** A beam that follows its target, but not quite fast enough. */
	private static void voidGaze(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		Vec3 eye = boss.position().add(0, boss.getBbHeight() * 0.65, 0);

		if (t == 1) {
			boss.mark = target.position();
			Assault.sound(level, eye, SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.7F);
		}

		Vec3 step = target.position().add(0, 0.5, 0).subtract(boss.mark);
		double speed = t < 26 ? 0.5 : 0.19 + 0.035 * boss.phase();
		boss.mark = step.length() <= speed ? target.position().add(0, 0.5, 0) : boss.mark.add(step.normalize().scale(speed));
		boss.face(boss.mark);

		if (t < 26) {
			if (t % 3 == 0) {
				Assault.line(level, eye, boss.mark, 1.5, ParticleTypes.PORTAL);
			}
		} else if (t < 90) {
			if (t == 26) {
				Assault.sound(level, eye, SoundEvents.WARDEN_SONIC_BOOM, 3, 0.6F);
			}

			boolean dig = t % 3 == 0;
			Vec3 end = Assault.beam(level, boss, eye, boss.mark, 48, 7, ParticleTypes.WITCH, dig ? 1.7 : 0, boss.home());
			Assault.line(level, eye, end, 1.4, ParticleTypes.END_ROD);
		}
	}

	/** Rises over its target and comes down like a falling tower. */
	private static void monolithCrash(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 1) {
			boss.angle = 0;
		}

		if (t < 36) {
			Vec3 above = target.position().add(0, 9, 0).subtract(boss.position());
			boss.setDeltaMovement(above.normalize().scale(Math.min(0.6, above.length() * 0.12)));

			if (t % 4 == 0) {
				Vec3 floor = Assault.ground(level, boss.getX(), boss.getZ(), target.getY());

				if (floor != null) {
					Assault.warnCircle(level, floor, 5, ParticleTypes.WITCH);
				}
			}
		} else if (boss.angle == 0) {
			boss.setDeltaMovement(0, t < 41 ? 0 : -1.5, 0);

			if (t > 41 && (boss.onGround() || t > 58)) {
				boss.angle = t;
				boss.mark = boss.position();
				Assault.burst(level, boss, boss.mark, 6, 19, Harm.MAGIC, 1.4);
				Assault.particles(level, ParticleTypes.EXPLOSION_EMITTER, boss.mark, 1, 0, 0);
				Assault.sound(level, boss.mark, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.4F);
				Destruction.crater(level, boss.mark, 4, boss.home());
			}
		} else if (t - boss.angle < 16) {
			boss.setDeltaMovement(Vec3.ZERO);
			Assault.shockwave(level, boss, boss.mark, 4 + (t - boss.angle) * 0.7, 9, boss.home());
		}
	}

	private static void voidOrbs(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 14 && t % 5 == 0 && (t - 15) / 5 < 3 + boss.phase()) {
			double angle = t * 1.3;
			Vec3 from = boss.position().add(Math.cos(angle) * 3, boss.getBbHeight() * 0.7, Math.sin(angle) * 3);
			boss.launch(level, BossProjectile.Kind.VOID_ORB, from, target.getBoundingBox().getCenter().subtract(from).normalize().scale(0.42), 9, target);
			Assault.sound(level, from, SoundEvents.SHULKER_SHOOT, 2, 0.6F);
		}
	}

	private static void gravityWell(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		Vec3 heart = boss.position().add(0, 1, 0);

		if (t == 1) {
			Assault.sound(level, heart, SoundEvents.BEACON_DEACTIVATE, 3, 0.5F);
		}

		if (t > 12 && t < 70) {
			for (int i = 0; i < 10; i++) {
				double angle = (t * 0.25 + i * Mth.TWO_PI / 10) % Mth.TWO_PI;
				double radius = 20 - (t * 3 + i * 17) % 200 / 10.0;
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, true, false, heart.x + Math.cos(angle) * radius, heart.y, heart.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
			}

			for (LivingEntity victim : Assault.victims(level, heart, 24, 10)) {
				Assault.shove(victim, heart.subtract(victim.position()).normalize().scale(0.075 + 0.01 * boss.phase()));
			}
		}

		if (t >= 50 && t < 74 && t % 4 == 0) {
			Assault.warnCircle(level, boss.position(), 7, ParticleTypes.WITCH);
		}

		if (t == 74) {
			Assault.burst(level, boss, heart, 7, 18, Harm.MAGIC, 1.6);
			Assault.particles(level, ParticleTypes.EXPLOSION_EMITTER, heart, 1, 0, 0);
			Assault.sound(level, heart, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.4F);
			Destruction.crater(level, heart, 5, boss.home());
		}
	}

	private static void collapse(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 10 && t <= 50 && t % 20 == 10) {
			markAndStrike(boss, level, target, 2 + boss.phase(), 28, 3, ParticleTypes.WITCH, at -> Assault.collapse(level, boss, at, 3, 3, 10, boss.home()));
		}
	}

	private static void callTheDeep(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t == 26) {
			Assault.summon(level, boss.position(), EntityType.WITHER_SKELETON, boss.phase(), 7, target);
			Assault.summon(level, boss.position(), EntityType.ENDERMITE, 2, 5, target);
			Assault.sound(level, boss.position(), SoundEvents.WITHER_SPAWN, 1.5F, 0.6F);
		}
	}

	// ---------------------------------------------------------------- World Shatterer

	private static void meteors(CitadelBoss boss, ServerLevel level, LivingEntity target, int t) {
		if (t >= 20 && t % (8 - boss.phase()) == 0 && t < 84) {
			var random = level.getRandom();
			double spread = level.getRandom().nextInt(3) == 0 ? 1 : 15;
			Vec3 at = Assault.ground(level, target.getX() + (random.nextDouble() - 0.5) * spread, target.getZ() + (random.nextDouble() - 0.5) * spread, target.getY());

			if (at != null) {
				Assault.warnCircle(level, at, 3, ParticleTypes.FLAME);
				Vec3 from = at.add((random.nextDouble() - 0.5) * 16, 34, (random.nextDouble() - 0.5) * 16);
				boss.launch(level, BossProjectile.Kind.METEOR, from, at.subtract(from).normalize().scale(1.25), 14, null);
			}
		}
	}

	// ---------------------------------------------------------------- shared

	private static Vec3 aimAhead(LivingEntity target) {
		return target.position().add(target.getX() - target.xo, 0, target.getZ() - target.zo).add(target.getDeltaMovement().multiply(8, 0, 8));
	}

	/** Marks the spot under the target and some random ones around it, then strikes all of them after the delay. */
	private static void markAndStrike(CitadelBoss boss, ServerLevel level, LivingEntity target, int count, int delay, double radius,
			ParticleOptions warning, java.util.function.Consumer<Vec3> strike) {
		var random = level.getRandom();

		for (int i = 0; i < count; i++) {
			double spread = i == 0 ? 0 : 14;
			Vec3 at = Assault.ground(level, target.getX() + (random.nextDouble() - 0.5) * spread, target.getZ() + (random.nextDouble() - 0.5) * spread, target.getY());

			if (at == null) {
				continue;
			}

			for (int warn = 1; warn < delay; warn += 5) {
				boss.schedule.in(warn, () -> Assault.warnCircle(level, at, radius, warning));
			}

			boss.schedule.in(delay, () -> strike.accept(at));
		}
	}
}
