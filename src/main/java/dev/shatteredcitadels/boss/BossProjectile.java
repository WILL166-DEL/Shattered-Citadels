package dev.shatteredcitadels.boss;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.registry.ModEntities;

public class BossProjectile extends Projectile {
	public enum Kind {
		BOULDER(1.6F), MAGMA_SHELL(1.1F), VOID_ORB(0.8F), METEOR(2.2F);

		public final float size;

		Kind(float size) {
			this.size = size;
		}

		public String texture() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	static final double GRAVITY = 0.05;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BossProjectile.class, EntityDataSerializers.INT);

	private double damage;
	private @Nullable LivingEntity target;
	private @Nullable BlockPos home;

	public BossProjectile(EntityType<? extends BossProjectile> type, Level level) {
		super(type, level);
	}

	public static void launch(ServerLevel level, LivingEntity owner, @Nullable BlockPos home, Kind kind, Vec3 from, Vec3 velocity, double damage,
			@Nullable LivingEntity target) {
		BossProjectile projectile = ModEntities.PROJECTILE.create(level, EntitySpawnReason.TRIGGERED);

		if (projectile == null) {
			return;
		}

		projectile.setOwner(owner);
		projectile.home = home;
		projectile.damage = damage;
		projectile.target = target;
		projectile.entityData.set(KIND, kind.ordinal());
		projectile.snapTo(from.x, from.y, from.z, 0, 0);
		projectile.setDeltaMovement(velocity);
		level.addFreshEntity(projectile);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
	}

	public Kind kind() {
		return Kind.values()[Mth.clamp(entityData.get(KIND), 0, Kind.values().length - 1)];
	}

	@Override
	public void tick() {
		super.tick();

		if (level() instanceof ServerLevel level) {
			steer();
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);

			if (hit.getType() != HitResult.Type.MISS || tickCount > 160) {
				land(level, hit.getType() == HitResult.Type.MISS ? position() : hit.getLocation());
				discard();
				return;
			}

			Assault.particles(level, switch (kind()) {
				case BOULDER -> ParticleTypes.CLOUD;
				case MAGMA_SHELL, METEOR -> ParticleTypes.FLAME;
				case VOID_ORB -> ParticleTypes.WITCH;
			}, position(), 3, 0.25, 0.01);
		}

		setPos(getX() + getDeltaMovement().x, getY() + getDeltaMovement().y, getZ() + getDeltaMovement().z);
	}

	private void steer() {
		Vec3 motion = getDeltaMovement();

		if (kind() == Kind.VOID_ORB) {
			if (target != null && target.isAlive() && tickCount < 110) {
				Vec3 wanted = target.getBoundingBox().getCenter().subtract(position()).normalize();
				setDeltaMovement(motion.normalize().lerp(wanted, 0.055).normalize().scale(Math.min(0.62, motion.length() + 0.004)));
				needsSync = true;
			}
		} else if (kind() != Kind.METEOR) {
			setDeltaMovement(motion.add(0, -GRAVITY, 0));
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return entity instanceof LivingEntity living && Assault.isFairTarget(living) && super.canHitEntity(entity);
	}

	private void land(ServerLevel level, Vec3 at) {
		if (!(getOwner() instanceof LivingEntity owner)) {
			return;
		}

		switch (kind()) {
			case BOULDER -> {
				Assault.burst(level, owner, at, 3.6, damage, Assault.Harm.HIT, 0.9);
				Assault.particles(level, ParticleTypes.EXPLOSION, at, 4, 1.2, 0);
				Assault.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
				Destruction.crater(level, at, 2.6, home);
			}
			case MAGMA_SHELL -> Assault.eruption(level, owner, at, 2.3, damage, home);
			case METEOR -> Assault.eruption(level, owner, at, 3.4, damage, home);
			case VOID_ORB -> {
				Assault.burst(level, owner, at, 2.4, damage, Assault.Harm.MAGIC, 0.4);
				Assault.particles(level, ParticleTypes.REVERSE_PORTAL, at, 50, 0.8, 0.3);
				Assault.sound(level, at, SoundEvents.SHULKER_BULLET_HIT, 2, 0.6F);
				Destruction.crater(level, at, 1.5, home);
			}
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}
}
