package dev.shatteredcitadels.boss;

import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.config.CitadelConfig;

/** Building blocks shared by every boss and by the Awakened Dragon: shockwaves, beams, craters, lightning and minions. */
public final class Assault {
	public static final String MINION_TAG = "shatteredcitadels_minion";

	public enum Harm {
		HIT, FIRE, MAGIC, LIGHTNING
	}

	private Assault() {
	}

	// ---------------------------------------------------------------- targets and damage

	public static boolean isFairTarget(LivingEntity entity) {
		return entity.isAlive() && !(entity instanceof Enemy) && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	public static List<LivingEntity> victims(ServerLevel level, Vec3 centre, double radius, double height) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius, height, radius), Assault::isFairTarget);
	}

	/** Damage in half hearts before armour, scaled by the config. */
	public static boolean strike(ServerLevel level, LivingEntity owner, LivingEntity victim, double damage, Harm harm) {
		DamageSource source = switch (harm) {
			case HIT, FIRE -> level.damageSources().mobAttack(owner);
			case MAGIC -> level.damageSources().indirectMagic(owner, owner);
			case LIGHTNING -> level.damageSources().lightningBolt();
		};

		if (harm == Harm.FIRE) {
			victim.igniteForSeconds(4);
		}

		return victim.hurtServer(level, source, (float) (damage * damageMultiplier(owner)));
	}

	private static double damageMultiplier(LivingEntity owner) {
		CitadelConfig config = CitadelConfig.get();
		double own = owner instanceof CitadelBoss boss ? config.stats(boss.kind()).damageMultiplier : config.dragon.damageMultiplier;
		return config.bosses.damageMultiplier * own;
	}

	public static void shove(LivingEntity victim, Vec3 motion) {
		victim.setDeltaMovement(victim.getDeltaMovement().add(motion));
		victim.hurtMarked = true;
	}

	/** Hurts and throws back everyone around a point. */
	public static void burst(ServerLevel level, LivingEntity owner, Vec3 centre, double radius, double damage, Harm harm, double knock) {
		for (LivingEntity victim : victims(level, centre, radius, radius)) {
			double distance = victim.getBoundingBox().getCenter().distanceTo(centre);

			if (distance <= radius + 0.8) {
				strike(level, owner, victim, damage * (1 - 0.5 * Math.min(1, distance / radius)), harm);
				shove(victim, flat(victim.position().subtract(centre)).scale(knock).add(0, knock * 0.35, 0));
			}
		}
	}

	public static Vec3 flat(Vec3 v) {
		Vec3 level = new Vec3(v.x, 0, v.z);
		return level.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : level.normalize();
	}

	// ---------------------------------------------------------------- effects

	public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	/** Visible from the whole arena, not only from 32 blocks. */
	public static void particles(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, true, true, at.x, at.y, at.z, count, spread, spread * 0.5, spread, speed);
	}

	/** A flat circle on the ground that warns where something will land. */
	public static void warnCircle(ServerLevel level, Vec3 centre, double radius, ParticleOptions particle) {
		int points = Math.max(8, (int) (radius * 7));

		for (int i = 0; i < points; i++) {
			double angle = i * Mth.TWO_PI / points;
			level.sendParticles(particle, true, true, centre.x + Math.cos(angle) * radius, centre.y + 0.15, centre.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	public static void line(ServerLevel level, Vec3 from, Vec3 to, double spacing, ParticleOptions particle) {
		Vec3 step = to.subtract(from);
		int points = Math.max(1, (int) (step.length() / spacing));

		for (int i = 0; i <= points; i++) {
			Vec3 at = from.add(step.scale((double) i / points));
			level.sendParticles(particle, true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
	}

	/** Standing height at this column, searching from a little above {@code nearY} down. Null over a hole. */
	public static @Nullable Vec3 ground(ServerLevel level, double x, double z, double nearY) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(nearY) + 5, Mth.floor(z));

		for (int i = 0; i < 24; i++) {
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
				return new Vec3(x, pos.getY() + 1, z);
			}

			pos.move(0, -1, 0);
		}

		return null;
	}

	// ---------------------------------------------------------------- attacks

	/**
	 * One step of a ring that runs outwards over the ground. It hurts whoever is standing on the ground when it passes, so
	 * players can jump over it. It cracks the outer ruins and leaves the protected core alone.
	 */
	public static void shockwave(ServerLevel level, LivingEntity owner, Vec3 centre, double radius, double damage, @Nullable BlockPos home) {
		int points = (int) (radius * 5) + 6;

		for (int i = 0; i < points; i++) {
			double angle = i * Mth.TWO_PI / points;
			Vec3 at = ground(level, centre.x + Math.cos(angle) * radius, centre.z + Math.sin(angle) * radius, centre.y);

			if (at == null) {
				continue;
			}

			BlockPos top = BlockPos.containing(at).below();
			BlockState state = level.getBlockState(top);

			if (i % 2 == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), true, false, at.x, at.y + 0.2, at.z, 4, 0.2, 0.2, 0.2, 0.15);
			}

			if (level.getRandom().nextFloat() < 0.22F) {
				Destruction.breakBlock(level, top, home);
			}
		}

		for (LivingEntity victim : victims(level, centre, radius + 1.5, 4)) {
			double distance = Math.sqrt(Mth.square(victim.getX() - centre.x) + Mth.square(victim.getZ() - centre.z));

			if (Math.abs(distance - radius) < 1.1 && victim.onGround() && strike(level, owner, victim, damage, Harm.HIT)) {
				shove(victim, flat(victim.position().subtract(centre)).scale(0.5).add(0, 0.55, 0));
			}
		}
	}

	/** A ray that burns whoever it touches and digs in where it ends. Returns the end point. */
	public static Vec3 beam(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 towards, double range, double damage, ParticleOptions core,
			double digRadius, @Nullable BlockPos home) {
		Vec3 far = from.add(towards.subtract(from).normalize().scale(range));
		BlockHitResult hit = level.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
		Vec3 end = hit.getLocation();
		line(level, from, end, 0.7, core);

		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), Assault::isFairTarget)) {
			if (victim.getBoundingBox().inflate(0.6).clip(from, end).isPresent()) {
				strike(level, owner, victim, damage, Harm.MAGIC);
			}
		}

		if (hit.getType() != HitResult.Type.MISS && digRadius > 0) {
			particles(level, ParticleTypes.EXPLOSION, end, 1, 0.3, 0);
			Destruction.crater(level, end, digRadius, home);
		}

		return end;
	}

	/** The bolt is only for show; the damage comes from the config like every other attack. */
	public static void lightning(ServerLevel level, LivingEntity owner, Vec3 at, double damage, @Nullable BlockPos home) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);

		if (bolt != null) {
			bolt.setVisualOnly(true);
			bolt.snapTo(at.x, at.y, at.z);
			level.addFreshEntity(bolt);
		}

		burst(level, owner, at, 2.6, damage, Harm.LIGHTNING, 0.4);
		particles(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.5, 0), 40, 1.4, 0.5);
		Destruction.crater(level, at.add(0, -0.5, 0), 1.6, home);
	}

	/** Magma explosion: damage, a crater, and some fire around the edge. */
	public static void eruption(ServerLevel level, LivingEntity owner, Vec3 at, double radius, double damage, @Nullable BlockPos home) {
		burst(level, owner, at, radius + 0.8, damage, Harm.FIRE, 0.7);
		particles(level, ParticleTypes.EXPLOSION, at, 3, radius * 0.4, 0);
		particles(level, ParticleTypes.LAVA, at, 24, radius * 0.4, 0);
		particles(level, ParticleTypes.FLAME, at.add(0, 0.5, 0), 40, radius * 0.4, 0.12);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.8F);
		Destruction.crater(level, at, radius, home);
		var random = level.getRandom();

		for (int i = 0; i < 6; i++) {
			Vec3 spot = ground(level, at.x + (random.nextDouble() - 0.5) * radius * 2.6, at.z + (random.nextDouble() - 0.5) * radius * 2.6, at.y);

			if (spot != null) {
				BlockPos pos = BlockPos.containing(spot);

				if (i < 3) {
					Destruction.scar(level, pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), home, false);
				} else {
					Destruction.scar(level, pos, BaseFireBlock.getState(level, pos), home, true);
				}
			}
		}
	}

	/** The floor gives way under a patch. */
	public static void collapse(ServerLevel level, LivingEntity owner, Vec3 at, double radius, int depth, double damage, @Nullable BlockPos home) {
		burst(level, owner, at, radius, damage, Harm.MAGIC, 0.1);
		particles(level, ParticleTypes.REVERSE_PORTAL, at, 60, radius * 0.5, 0.2);
		sound(level, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 2, 0.6F);
		int reach = Mth.ceil(radius);

		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				if (x * x + z * z <= radius * radius) {
					for (int y = 0; y < depth; y++) {
						Destruction.breakBlock(level, BlockPos.containing(at.x + x, at.y - 1 - y, at.z + z), home);
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- minions

	public static int countMinions(ServerLevel level, Vec3 centre) {
		return level.getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(96), mob -> mob.isAlive() && mob.entityTags().contains(MINION_TAG)).size();
	}

	public static void summon(ServerLevel level, Vec3 centre, EntityType<? extends Mob> type, int count, double spread, @Nullable LivingEntity target) {
		int room = CitadelConfig.get().bosses.maxMinions - countMinions(level, centre);
		var random = level.getRandom();

		for (int i = 0; i < Math.min(count, room); i++) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			Vec3 spot = ground(level, centre.x + Math.cos(angle) * spread, centre.z + Math.sin(angle) * spread, centre.y);

			if (spot == null) {
				continue;
			}

			Mob minion = type.spawn(level, BlockPos.containing(spot), EntitySpawnReason.EVENT);

			if (minion != null) {
				minion.addTag(MINION_TAG);
				minion.setTarget(target);
				particles(level, ParticleTypes.REVERSE_PORTAL, spot.add(0, 1, 0), 30, 0.5, 0.1);
			}
		}
	}

	public static void dismissMinions(ServerLevel level, Vec3 centre) {
		Predicate<Mob> ours = mob -> mob.entityTags().contains(MINION_TAG);

		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(128), ours)) {
			particles(level, ParticleTypes.POOF, mob.position().add(0, 1, 0), 12, 0.4, 0.02);
			mob.discard();
		}
	}
}
