package dev.shatteredcitadels.boss;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.block.CitadelSealBlockEntity;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.registry.ModEntities;

/** One class for all five citadel bosses. What makes them different is their {@link BossKind} and their {@link MoveSets}. */
public class CitadelBoss extends Monster {
	/** Index of the running move plus one, or 0. */
	private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(CitadelBoss.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CitadelBoss.class, EntityDataSerializers.INT);
	/** Minecraft allows at most 1024 health, so bigger bosses take proportionally less damage instead. */
	private static final double HEALTH_LIMIT = 1000;
	private static final double SEARCH_RANGE = 52;
	private static final int DEATH_TICKS = 60;
	private static final int EMERGE = 100;
	private static final int ENRAGE = 101;

	/** Screen shake and dust. Set by the client only. */
	public interface Effects {
		void impact(CitadelBoss boss, float strength);

		void footstep(CitadelBoss boss);
	}

	public static @Nullable Effects effects;

	private final BossKind kind;
	private final ServerBossEvent bar;

	// Scratch space for the running move.
	final Scheduler schedule = new Scheduler();
	Vec3 mark = Vec3.ZERO;
	Vec3 aim = new Vec3(1, 0, 0);
	double angle;

	/** Client: smoothed movement for the model. */
	public final Motion motion = new Motion();

	public static final class Motion {
		public float airborne;
		public float forward;
		public float side;
		public float lean;
		private float last;

		public void update(CitadelBoss boss, float partialTick) {
			float now = boss.tickCount + partialTick;
			float step = Mth.clamp(now - last, 0, 2);
			last = now;
			float yaw = boss.yBodyRot * Mth.DEG_TO_RAD;
			double dx = boss.getX() - boss.xo;
			double dz = boss.getZ() - boss.zo;
			forward = Mth.lerp(Math.min(1, step * 0.14F), forward, (float) (-Mth.sin(yaw) * dx + Mth.cos(yaw) * dz) * 2.2F);
			side = Mth.lerp(Math.min(1, step * 0.14F), side, (float) (Mth.cos(yaw) * dx + Mth.sin(yaw) * dz) * 2.2F);
			lean = Mth.lerp(Math.min(1, step * 0.15F), lean, Mth.clamp(Mth.wrapDegrees(boss.yBodyRot - boss.yBodyRotO) / 12, -1, 1));
			airborne = Mth.lerp(Math.min(1, step * 0.45F), airborne, boss.onGround() ? 0 : 1);
		}
	}

	private @Nullable BlockPos home;
	private boolean fromSeal;
	private double damageScale = 1;
	private int moveTicks;
	private int cooldown = 50;
	private int lastMove = -1;
	private int aloneTicks;
	private int graceTicks;
	private int footwork;
	private double flight;
	private int turn = 1;
	private boolean wasInAir;
	private int lastStep;
	private final Set<UUID> fighters = new HashSet<>();

	public CitadelBoss(EntityType<? extends CitadelBoss> type, Level level, BossKind kind) {
		super(type, level);
		this.kind = kind;
		this.bar = new ServerBossEvent(UUID.randomUUID(), kind.displayName(), kind.barColor, BossEvent.BossBarOverlay.NOTCHED_6);
		this.bar.setDarkenScreen(true).setPlayBossMusic(true);
		this.xpReward = 400;
		setNoGravity(kind.flying);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes(BossKind kind) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, Math.min(HEALTH_LIMIT, kind.defaultHealth))
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 10)
				.add(Attributes.ARMOR, 8)
				.add(Attributes.FOLLOW_RANGE, 64)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.STEP_HEIGHT, 1.6);
	}

	/** @param seal the citadel seal that called the boss, or null if a command did */
	public static @Nullable CitadelBoss summon(ServerLevel level, BossKind kind, Vec3 at, @Nullable BlockPos seal) {
		CitadelBoss boss = ModEntities.boss(kind).create(level, EntitySpawnReason.TRIGGERED);

		if (boss == null) {
			return null;
		}

		// Wakes up looking at whoever called it.
		Player nearest = level.getNearestPlayer(at.x, at.y, at.z, SEARCH_RANGE, false);
		float turn = nearest == null ? 0 : (float) (Math.toDegrees(Math.atan2(nearest.getZ() - at.z, nearest.getX() - at.x)) - 90);
		boss.snapTo(at.x, at.y, at.z, turn, 0);
		boss.setYBodyRot(turn);
		boss.setYHeadRot(turn);
		boss.home = seal == null ? BlockPos.containing(at) : seal;
		boss.fromSeal = seal != null;
		int players = Math.max(1, level.getPlayers(player -> Assault.isFairTarget(player) && player.distanceToSqr(at) < SEARCH_RANGE * SEARCH_RANGE).size());
		boss.applyHealth(players);
		boss.setHealth(boss.getMaxHealth());
		boss.graceTicks = MoveSets.EMERGE.duration();
		boss.entityData.set(MOVE, EMERGE);
		level.addFreshEntity(boss);
		Assault.sound(level, at, SoundEvents.WITHER_SPAWN, 3, 0.7F);
		Assault.particles(level, ParticleTypes.EXPLOSION_EMITTER, at.add(0, 2, 0), 1, 0, 0);
		return boss;
	}

	private void applyHealth(int players) {
		CitadelConfig config = CitadelConfig.get();
		double health = config.stats(kind).health * config.bosses.healthMultiplier * (1 + Math.max(0, config.bosses.healthPerExtraPlayer) * (players - 1));
		health = Math.max(1, health);
		damageScale = Math.min(1, HEALTH_LIMIT / health);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(HEALTH_LIMIT, health));
	}

	// ---------------------------------------------------------------- state

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MOVE, 0);
		builder.define(PHASE, 1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);

		if (MOVE.equals(accessor) && level().isClientSide()) {
			moveTicks = 0;
		}
	}

	public BossKind kind() {
		return kind;
	}

	/** 1, 2 or 3. */
	public int phase() {
		return entityData.get(PHASE);
	}

	public @Nullable Move move() {
		int index = entityData.get(MOVE) - 1;
		List<Move> moves = MoveSets.of(kind);

		if (index + 1 == EMERGE || index + 1 == ENRAGE) {
			return index + 1 == EMERGE ? MoveSets.EMERGE : MoveSets.ENRAGE;
		}

		return index >= 0 && index < moves.size() ? moves.get(index) : null;
	}

	public int moveTicks() {
		return moveTicks;
	}

	/** Middle of the arena. */
	public BlockPos home() {
		return home == null ? blockPosition() : home;
	}

	public Set<UUID> fighters() {
		return fighters;
	}

	/** For the command and tests: starts an attack right away. */
	public boolean forceMove(String id) {
		List<Move> moves = MoveSets.of(kind);

		for (int i = 0; i < moves.size(); i++) {
			if (moves.get(i).id().equals(id)) {
				start(i);
				return true;
			}
		}

		return false;
	}

	// ---------------------------------------------------------------- thinking

	@Override
	public void tick() {
		super.tick();

		if (level().isClientSide()) {
			if (move() != null) {
				moveTicks++;
			}

			if (effects != null) {
				feelHeavy(effects);
			}
		}
	}

	/** Client: the ground answers to steps, blows and landings. */
	private void feelHeavy(Effects effects) {
		Move move = move();

		if (move != null && moveTicks == move.windup()) {
			switch (move.pose()) {
				case SLAM -> effects.impact(this, 1);
				case ENRAGE -> effects.impact(this, 0.8F);
				case CHARGE, ROAR, EMERGE -> effects.impact(this, 0.45F);
				default -> {
				}
			}
		}

		boolean inAir = !onGround();

		if (wasInAir && !inAir && move != null && move.pose() == Move.Pose.LEAP) {
			effects.impact(this, 1.3F);
		}

		wasInAir = inAir;
		int step = Mth.floor(walkAnimation.position() * 0.45F / Mth.PI);

		if (!kind.flying && step != lastStep && onGround() && walkAnimation.speed() > 0.15F) {
			effects.footstep(this);
		}

		lastStep = step;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));

		if (home == null) {
			home = blockPosition();
		}

		if (graceTicks > 0) {
			graceTicks--;
		}

		LivingEntity target = findTarget(level);
		setTarget(target);

		if (target == null) {
			stopMove();
			schedule.clear();
			getNavigation().stop();
			setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));

			if (++aloneTicks > CitadelConfig.get().bosses.resetAfterSecondsAlone * 20) {
				giveUp(level);
			}

			return;
		}

		aloneTicks = 0;
		schedule.tick();
		updatePhase(level);
		returnIfLost(level);
		Move move = move();

		if (move != null) {
			moveTicks++;
			getNavigation().stop();

			if (kind.flying && move.pose() != Move.Pose.DIVE && move.pose() != Move.Pose.LEAP && move.pose() != Move.Pose.EMERGE) {
				hover(level, target, 0.4);
			}

			move.action().tick(this, level, target, moveTicks);

			if (moveTicks >= move.duration()) {
				stopMove();
				double pause = (phase() == 3 ? 14 : phase() == 2 ? 24 : 36) + random.nextInt(14);
				cooldown = (int) (pause * CitadelConfig.get().bosses.attackCooldownMultiplier);
			}

			return;
		}

		approach(level, target);

		if (--cooldown <= 0) {
			chooseMove(target);
		}
	}

	private @Nullable LivingEntity findTarget(ServerLevel level) {
		if (getTarget() instanceof Player current && Assault.isFairTarget(current) && current.level() == level
				&& current.distanceToSqr(Vec3.atCenterOf(home())) < SEARCH_RANGE * SEARCH_RANGE && tickCount % 160 != 0) {
			return current;
		}

		// Now and then the boss turns to somebody else, so that no one is left alone at the back.
		List<ServerPlayer> players = level.getPlayers(player -> Assault.isFairTarget(player)
				&& player.distanceToSqr(Vec3.atCenterOf(home())) < SEARCH_RANGE * SEARCH_RANGE);
		return players.isEmpty() ? null : players.get(random.nextInt(players.size()));
	}

	private void chooseMove(LivingEntity target) {
		List<Move> moves = MoveSets.of(kind);
		double distance = distanceTo(target);
		int total = 0;

		for (int i = 0; i < moves.size(); i++) {
			total += weight(moves.get(i), i, distance);
		}

		if (total == 0) {
			return;
		}

		int pick = random.nextInt(total);

		for (int i = 0; i < moves.size(); i++) {
			pick -= weight(moves.get(i), i, distance);

			if (pick < 0) {
				start(i);
				return;
			}
		}
	}

	private int weight(Move move, int index, double distance) {
		return index == lastMove || phase() < move.minPhase() || distance < move.minRange() || distance > move.maxRange() ? 0 : move.weight();
	}

	private void start(int index) {
		lastMove = index;
		moveTicks = 0;
		entityData.set(MOVE, index + 1);
	}

	private void stopMove() {
		moveTicks = 0;
		entityData.set(MOVE, 0);
	}

	private void updatePhase(ServerLevel level) {
		float health = getHealth() / getMaxHealth();
		int wanted = health < 0.34F ? 3 : health < 0.67F ? 2 : 1;

		if (wanted <= phase()) {
			return;
		}

		entityData.set(PHASE, wanted);
		stopMove();
		cooldown = 20;
		graceTicks = MoveSets.ENRAGE.duration();
		entityData.set(MOVE, ENRAGE);
	}

	// ---------------------------------------------------------------- moving

	private void approach(ServerLevel level, LivingEntity target) {
		if (kind.flying) {
			hover(level, target, 1);
			return;
		}

		getLookControl().setLookAt(target, 20, 20);
		double distance = distanceTo(target);
		double speed = phase() == 3 ? 1.4 : 1.15;

		if (distance > 11) {
			getNavigation().moveTo(target, speed);
			footwork = 0;
			return;
		}

		// Close by it prowls around its target instead of standing still, and changes direction now and then.
		if (--footwork <= 0 || getNavigation().isDone()) {
			footwork = 18 + random.nextInt(24);

			if (random.nextInt(3) == 0) {
				turn = -turn;
			}

			Vec3 out = Assault.flat(position().subtract(target.position())).yRot(turn * (0.7F + random.nextFloat() * 0.6F));
			double radius = getBbWidth() + 2.5 + random.nextDouble() * 3;
			Vec3 spot = Assault.ground(level, target.getX() + out.x * radius, target.getZ() + out.z * radius, target.getY());

			if (spot != null) {
				getNavigation().moveTo(spot.x, spot.y, spot.z, speed);
			}
		}
	}

	/** Circles the target at a distance, a few blocks above the floor. */
	private void hover(ServerLevel level, LivingEntity target, double speed) {
		boolean light = kind == BossKind.STORM_HERALD;

		if (--footwork <= 0) {
			footwork = light ? 30 + random.nextInt(40) : 70 + random.nextInt(60);
			turn = random.nextBoolean() ? 1 : -1;

			// A quick sidestep, so that it never drifts along a line you can predict.
			if (light && speed == 1) {
				Vec3 side = Assault.flat(target.position().subtract(position())).yRot(turn * Mth.HALF_PI);
				setDeltaMovement(getDeltaMovement().add(side.scale(0.9)));
				Assault.particles(level, ParticleTypes.ELECTRIC_SPARK, position().add(0, 1.5, 0), 20, 0.6, 0.2);
			}
		}

		flight += turn * (light ? 0.028 : 0.014);
		double turn = flight;
		double distance = (light ? 9 : 8) + Math.sin(tickCount * 0.03) * 3;
		Vec3 middle = target.position().lerp(Vec3.atCenterOf(home()), 0.35);
		Vec3 floor = Assault.ground(level, getX(), getZ(), getY());
		double height = Math.min(target.getY() + 3.5, floor == null ? home().getY() + 4 : floor.y + 3.5) + Math.sin(tickCount * 0.07) * (light ? 1.3 : 0.7);
		Vec3 wanted = new Vec3(middle.x + Math.cos(turn) * distance, height, middle.z + Math.sin(turn) * distance);
		Vec3 way = wanted.subtract(position());
		Vec3 motion = way.length() < 0.6 ? Vec3.ZERO : way.normalize().scale(Math.min(light ? 0.5 : 0.36, way.length() * 0.1) * speed);
		setDeltaMovement(getDeltaMovement().lerp(motion, 0.14));
		face(target.position());
	}

	void face(Vec3 point) {
		float yaw = (float) (Mth.atan2(point.z - getZ(), point.x - getX()) * Mth.RAD_TO_DEG) - 90;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	void blinkTo(ServerLevel level, Vec3 spot) {
		Assault.particles(level, ParticleTypes.REVERSE_PORTAL, position().add(0, 1.5, 0), 50, 0.7, 0.2);
		Assault.sound(level, position(), SoundEvents.ENDERMAN_TELEPORT, 2, 0.7F);
		teleportTo(spot.x, spot.y, spot.z);
		setDeltaMovement(Vec3.ZERO);
		Assault.particles(level, ParticleTypes.ELECTRIC_SPARK, spot.add(0, 1.5, 0), 50, 0.7, 0.3);
	}

	private void returnIfLost(ServerLevel level) {
		Vec3 middle = Vec3.atBottomCenterOf(home());
		boolean fell = getY() < home().getY() - 12 || getY() < level.getMinY() + 2;

		if (fell || position().subtract(middle).horizontalDistance() > 38) {
			stopMove();
			Vec3 spot = Assault.ground(level, middle.x, middle.z, middle.y + 2);
			blinkTo(level, (spot == null ? middle : spot).add(0, kind.flying ? 3 : 0, 0));
		}
	}

	private void giveUp(ServerLevel level) {
		if (fromSeal && level.getBlockEntity(home()) instanceof CitadelSealBlockEntity seal) {
			seal.rearm();
		}

		Assault.dismissMinions(level, position());
		discard();
	}

	// ---------------------------------------------------------------- shooting

	Vec3 handPosition() {
		return position().add(0, getBbHeight() * 0.85, 0).add(getForward().multiply(1, 0, 1).normalize().scale(getBbWidth() * 0.6));
	}

	/** High arc that comes down on the given point. */
	void lob(ServerLevel level, BossProjectile.Kind type, Vec3 from, Vec3 to, double damage) {
		Vec3 way = to.subtract(from);
		double time = Mth.clamp(way.horizontalDistance() * 1.5, 24, 55);
		Vec3 velocity = new Vec3(way.x / time, way.y / time + BossProjectile.GRAVITY * time / 2, way.z / time);
		launch(level, type, from, velocity, damage, null);
	}

	void launch(ServerLevel level, BossProjectile.Kind type, Vec3 from, Vec3 velocity, double damage, @Nullable LivingEntity homingTarget) {
		BossProjectile.launch(level, this, home, type, from, velocity, damage, homingTarget);
	}

	// ---------------------------------------------------------------- being hit

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}

		// The arena itself (lava, falling, other bosses' leftovers) does not wear the boss down.
		if (graceTicks > 0 || source.getEntity() == null || source.getEntity() == this || source.getEntity() instanceof CitadelBoss) {
			return false;
		}

		if (source.getEntity() instanceof ServerPlayer player) {
			fighters.add(player.getUUID());
		}

		double limit = CitadelConfig.get().bosses.maxDamagePerHit;
		float amount = (float) (damage * damageScale);

		if (limit > 0 && limit < 1) {
			amount = (float) Math.min(amount, getMaxHealth() * limit);
		}

		return super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		if (level() instanceof ServerLevel level && !isRemoved()) {
			for (ServerPlayer player : level.getPlayers(player -> Assault.isFairTarget(player) && player.distanceToSqr(this) < SEARCH_RANGE * SEARCH_RANGE)) {
				fighters.add(player.getUUID());
			}

			schedule.clear();
			stopMove();
			Assault.dismissMinions(level, position());
			bar.setProgress(0);

			if (fromSeal && level.getBlockEntity(home()) instanceof CitadelSealBlockEntity seal) {
				seal.markCleared();
			}
		}

		// Fires Fabric's AFTER_DEATH event, which BossDeathListener is waiting for.
		super.die(source);
	}

	@Override
	protected void tickDeath() {
		deathTime++;
		setDeltaMovement(Vec3.ZERO);

		if (level() instanceof ServerLevel level) {
			if (deathTime % 6 == 0) {
				Vec3 spot = new Vec3(getRandomX(0.6), getRandomY(), getRandomZ(0.6));
				Assault.particles(level, ParticleTypes.EXPLOSION, spot, 2, 0.5, 0);
				Assault.sound(level, spot, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.6F + deathTime * 0.01F);
			}

			if (deathTime >= DEATH_TICKS && !isRemoved()) {
				Assault.particles(level, ParticleTypes.EXPLOSION_EMITTER, position().add(0, 2, 0), 1, 0, 0);
				Assault.particles(level, ParticleTypes.POOF, position().add(0, 2, 0), 60, 1.5, 0.1);
				remove(Entity.RemovalReason.KILLED);
			}
		}
	}

	// ---------------------------------------------------------------- rules of being a boss

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public void setCustomName(@Nullable Component name) {
		super.setCustomName(name);
		bar.setName(name == null ? kind.displayName() : name);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (kind) {
			case BASTION_COLOSSUS -> SoundEvents.IRON_GOLEM_HURT;
			case CALDERA_FORGEMASTER -> SoundEvents.BLAZE_HURT;
			case STORM_HERALD -> SoundEvents.BREEZE_HURT;
			case ABYSSAL_MONOLITH -> SoundEvents.WARDEN_HURT;
			case WORLD_SHATTERER -> SoundEvents.RAVAGER_HURT;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	// ---------------------------------------------------------------- saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("home", BlockPos.CODEC, home);
		output.putBoolean("from_seal", fromSeal);
		output.putInt("phase", phase());
		output.putDouble("damage_scale", damageScale);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("home", BlockPos.CODEC).orElse(null);
		fromSeal = input.getBooleanOr("from_seal", false);
		entityData.set(PHASE, Mth.clamp(input.getIntOr("phase", 1), 1, 3));
		damageScale = input.getDoubleOr("damage_scale", 1);
	}
}
