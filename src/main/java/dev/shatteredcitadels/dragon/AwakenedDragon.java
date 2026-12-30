package dev.shatteredcitadels.dragon;

import java.util.List;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.Assault;
import dev.shatteredcitadels.boss.BossProjectile;
import dev.shatteredcitadels.boss.Scheduler;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.registry.ModEntities;

/**
 * The dragon that replaces the vanilla one.
 *
 * <p>Flight, landing, the healing crystals, the exit portal and the boss bar are vanilla's own, because this is still an
 * {@link EnderDragon} and still belongs to the End's dragon fight. On top of that it has three stages with their own attacks.
 */
public class AwakenedDragon extends EnderDragon {
	public enum Stage {
		/** Full health to two thirds. Nearly untouchable while end crystals are alive. */
		CRYSTAL_AEGIS,
		/** Two thirds to one third. Breaks the island apart, pulls players into rifts. */
		VOIDSTORM,
		/** Last third. Some crystals return, and the sky falls. */
		CATACLYSM
	}

	private static final double HEALTH_LIMIT = 1000;
	private static final int TRANSITION_TICKS = 70;
	private static final double ARENA = 160;

	private final Scheduler schedule = new Scheduler();
	private Stage stage = Stage.CRYSTAL_AEGIS;
	private double damageScale = 1;
	private int transition;
	private int cooldown = 160;
	private int waveCooldown = 500;
	private int crystals;
	private int beamTicks;
	private Vec3 beamSpot = Vec3.ZERO;
	private int beamTarget = -1;
	private boolean rewarded;

	public AwakenedDragon(EntityType<? extends AwakenedDragon> type, Level level) {
		super(type, level);
	}

	/** Vanilla's constructor ignores the type it is given and always says "ender_dragon". Everything else asks this method. */
	@Override
	public EntityType<?> getType() {
		return ModEntities.AWAKENED_DRAGON;
	}

	void prepare(int players) {
		CitadelConfig config = CitadelConfig.get();
		double health = config.dragon.health * config.bosses.healthMultiplier * (1 + Math.max(0, config.bosses.healthPerExtraPlayer) * (Math.max(1, players) - 1));
		health = Math.max(1, health);
		damageScale = Math.min(1, HEALTH_LIMIT / health);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(HEALTH_LIMIT, health));
		setHealth(getMaxHealth());
		enter(Stage.CRYSTAL_AEGIS);
	}

	public Stage stage() {
		return stage;
	}

	/** The boss bar of the vanilla fight shows the dragon's custom name. */
	private void enter(Stage next) {
		stage = next;
		setCustomName(Component.translatable("entity.shatteredcitadels.awakened_dragon." + next.name().toLowerCase(java.util.Locale.ROOT)));
	}

	// ---------------------------------------------------------------- fighting

	@Override
	public void aiStep() {
		super.aiStep();

		if (level() instanceof ServerLevel level && !isDeadOrDying() && !isDying()) {
			think(level);
		}
	}

	private boolean isDying() {
		return getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING;
	}

	private void think(ServerLevel level) {
		if (tickCount % 20 == 1) {
			crystals = countCrystals(level);
		}

		updateStage(level);

		if (transition > 0) {
			transition--;
			Assault.particles(level, ParticleTypes.REVERSE_PORTAL, position().add(0, 2, 0), 30, 4, 0.3);
			return;
		}

		List<ServerPlayer> players = level.getPlayers(player -> Assault.isFairTarget(player) && player.position().horizontalDistance() < ARENA);

		if (players.isEmpty()) {
			schedule.clear();
			beamTicks = 0;
			return;
		}

		schedule.tick();

		if (beamTicks > 0) {
			sweepBeam(level);
			return;
		}

		ServerPlayer target = players.get(random.nextInt(players.size()));

		if (--waveCooldown <= 0) {
			waveCooldown = 900 - stage.ordinal() * 200;
			summonWave(level, target);
		}

		if (--cooldown <= 0) {
			cooldown = (int) ((150 - stage.ordinal() * 35 + random.nextInt(40)) * CitadelConfig.get().bosses.attackCooldownMultiplier);
			attack(level, target);
		}
	}

	private void updateStage(ServerLevel level) {
		float health = getHealth() / getMaxHealth();
		Stage wanted = health < 0.34F ? Stage.CATACLYSM : health < 0.67F ? Stage.VOIDSTORM : Stage.CRYSTAL_AEGIS;

		if (wanted.ordinal() <= stage.ordinal()) {
			return;
		}

		enter(wanted);
		transition = TRANSITION_TICKS;
		beamTicks = 0;
		cooldown = 40;
		waveCooldown = 60;
		schedule.clear();
		Assault.sound(level, position(), SoundEvents.ENDER_DRAGON_GROWL, 10, 0.5F);
		level.players().forEach(player -> player.sendSystemMessage(Component.translatable(
				"message.shatteredcitadels.dragon." + wanted.name().toLowerCase(java.util.Locale.ROOT))));

		if (wanted == Stage.CATACLYSM) {
			restoreCrystals(level, 2);
		}
	}

	/** For the command and tests. */
	public void attack(ServerLevel level, LivingEntity target) {
		int pick = random.nextInt(3);

		switch (stage) {
			case CRYSTAL_AEGIS -> {
				if (pick == 0 && crystals > 0) {
					crystalLances(level, target);
				} else if (pick == 1) {
					startBeam(target, 60);
				} else {
					fireballs(level, target, 3);
				}
			}
			case VOIDSTORM -> {
				if (pick == 0) {
					voidRifts(level, target);
				} else if (pick == 1) {
					startBeam(target, 90);
				} else {
					fireballs(level, target, 5);
				}
			}
			case CATACLYSM -> {
				if (pick == 0) {
					meteors(level, target);
				} else if (pick == 1) {
					startBeam(target, 120);
				} else {
					voidRifts(level, target);
					fireballs(level, target, 3);
				}
			}
		}
	}

	private void fireballs(ServerLevel level, LivingEntity target, int count) {
		for (int i = 0; i < count; i++) {
			schedule.in(1 + i * 9, () -> {
				Vec3 from = head.position().add(0, 0.5, 0);
				Vec3 aim = target.getEyePosition().add((random.nextDouble() - 0.5) * 5, 0, (random.nextDouble() - 0.5) * 5);
				DragonFireball ball = new DragonFireball(level, this, aim.subtract(from).normalize());
				ball.snapTo(from.x, from.y, from.z, 0, 0);
				level.addFreshEntity(ball);
				Assault.sound(level, from, SoundEvents.ENDER_DRAGON_SHOOT, 6, 0.8F);
			});
		}
	}

	/** Living crystals fire at marked spots. One more reason to break them first. */
	private void crystalLances(ServerLevel level, LivingEntity target) {
		List<EndCrystal> alive = crystals(level);

		for (int i = 0; i < Math.min(4, alive.size()); i++) {
			EndCrystal crystal = alive.get(random.nextInt(alive.size()));
			double spread = i == 0 ? 0 : 12;
			Vec3 spot = Assault.ground(level, target.getX() + (random.nextDouble() - 0.5) * spread, target.getZ() + (random.nextDouble() - 0.5) * spread, target.getY());

			if (spot == null) {
				continue;
			}

			for (int t = 1; t < 32; t += 5) {
				schedule.in(t, () -> Assault.warnCircle(level, spot, 2.5, ParticleTypes.END_ROD));
			}

			schedule.in(34, () -> {
				if (!crystal.isRemoved()) {
					Assault.line(level, crystal.position().add(0, 1, 0), spot, 0.8, ParticleTypes.WITCH);
					Assault.collapse(level, this, spot, 2.5, 2, 13, null);
				}
			});
		}
	}

	private void voidRifts(ServerLevel level, LivingEntity target) {
		for (int i = 0; i < 3; i++) {
			double spread = i == 0 ? 0 : 22;
			Vec3 spot = Assault.ground(level, target.getX() + (random.nextDouble() - 0.5) * spread, target.getZ() + (random.nextDouble() - 0.5) * spread, target.getY());

			if (spot == null) {
				continue;
			}

			for (int t = 1; t < 60; t++) {
				boolean ring = t % 6 == 0;
				schedule.in(t, () -> {
					if (ring) {
						Assault.warnCircle(level, spot, 4, ParticleTypes.WITCH);
					}

					Assault.particles(level, ParticleTypes.REVERSE_PORTAL, spot.add(0, 1, 0), 6, 1.5, 0.1);

					for (LivingEntity victim : Assault.victims(level, spot, 11, 6)) {
						Assault.shove(victim, spot.subtract(victim.position()).normalize().scale(0.06));
					}
				});
			}

			schedule.in(61, () -> Assault.collapse(level, this, spot, 4, 5, 14, null));
		}
	}

	private void meteors(ServerLevel level, LivingEntity target) {
		for (int i = 0; i < 16; i++) {
			boolean direct = i % 4 == 0;
			schedule.in(1 + i * 5, () -> {
				double spread = direct ? 1 : 26;
				Vec3 spot = Assault.ground(level, target.getX() + (random.nextDouble() - 0.5) * spread, target.getZ() + (random.nextDouble() - 0.5) * spread, target.getY());

				if (spot != null) {
					Assault.warnCircle(level, spot, 3.2, ParticleTypes.FLAME);
					Vec3 from = spot.add((random.nextDouble() - 0.5) * 20, 42, (random.nextDouble() - 0.5) * 20);
					BossProjectile.launch(level, this, null, BossProjectile.Kind.METEOR, from, spot.subtract(from).normalize().scale(1.3), 14, null);
				}
			});
		}
	}

	/** The breath beam draws a thin line first, then burns a trench that chases its target. */
	private void startBeam(LivingEntity target, int ticks) {
		beamTicks = ticks + 25;
		beamTarget = target.getId();
		beamSpot = target.position().add((random.nextDouble() - 0.5) * 16, 0, (random.nextDouble() - 0.5) * 16);

		if (level() instanceof ServerLevel level) {
			Assault.sound(level, position(), SoundEvents.WARDEN_SONIC_CHARGE, 8, 0.5F);
		}
	}

	private void sweepBeam(ServerLevel level) {
		beamTicks--;

		if (!(level.getEntity(beamTarget) instanceof LivingEntity target) || !Assault.isFairTarget(target)) {
			beamTicks = 0;
			return;
		}

		Vec3 from = head.position().add(0, 0.5, 0);
		Vec3 way = target.position().subtract(beamSpot);
		double speed = 0.24 + stage.ordinal() * 0.05;
		beamSpot = way.length() <= speed ? target.position() : beamSpot.add(way.normalize().scale(speed));
		int fired = tickCount % 4;
		boolean warming = beamTicks > (stage == Stage.CRYSTAL_AEGIS ? 60 : stage == Stage.VOIDSTORM ? 90 : 120);

		if (warming) {
			if (fired == 0) {
				Assault.line(level, from, beamSpot, 2, ParticleTypes.PORTAL);
				Assault.warnCircle(level, beamSpot, 2, ParticleTypes.WITCH);
			}

			return;
		}

		Vec3 end = Assault.beam(level, this, from, beamSpot, 120, 9, ParticleTypes.WITCH, fired == 0 ? 2.2 : 0, null);
		Assault.particles(level, ParticleTypes.REVERSE_PORTAL, end, 12, 0.8, 0.3);

		if (beamTicks % 12 == 0) {
			Assault.sound(level, end, SoundEvents.WARDEN_SONIC_BOOM, 2, 0.6F);
		}
	}

	private void summonWave(ServerLevel level, LivingEntity target) {
		int count = CitadelConfig.get().dragon.minionsPerWave;
		Assault.summon(level, target.position(), EntityType.ENDERMITE, count, 8, target);

		if (stage != Stage.CRYSTAL_AEGIS) {
			Assault.summon(level, target.position(), EntityType.ENDERMAN, count / 2, 12, target);
		}

		if (stage == Stage.CATACLYSM) {
			Assault.summon(level, target.position(), EntityType.WITHER_SKELETON, count / 2, 10, target);
		}
	}

	// ---------------------------------------------------------------- crystals

	private List<EndCrystal> crystals(ServerLevel level) {
		return level.getEntitiesOfClass(EndCrystal.class, new AABB(-80, level.getMinY(), -80, 80, level.getMaxY(), 80), crystal -> !crystal.isRemoved() && crystal.getY() > 70);
	}

	private int countCrystals(ServerLevel level) {
		return crystals(level).size();
	}

	/** Puts a new crystal on every {@code step}-th pillar that has lost its own. */
	void restoreCrystals(ServerLevel level, int step) {
		int index = 0;

		for (EndSpikeFeature.EndSpike spike : EndSpikeFeature.getSpikesForLevel(level)) {
			if (index++ % step != 0 || !level.getEntitiesOfClass(EndCrystal.class, spike.getTopBoundingBox()).isEmpty()) {
				continue;
			}

			EndCrystal crystal = new EndCrystal(level, spike.getCenterX() + 0.5, spike.getHeight() + 1, spike.getCenterZ() + 0.5);
			level.addFreshEntity(crystal);
			Assault.particles(level, ParticleTypes.END_ROD, crystal.position().add(0, 1, 0), 40, 0.6, 0.2);
		}

		crystals = countCrystals(level);
	}

	public boolean isShielded() {
		return stage == Stage.CRYSTAL_AEGIS && crystals > 0;
	}

	// ---------------------------------------------------------------- being hit and dying

	@Override
	public boolean hurt(ServerLevel level, EnderDragonPart part, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(level, part, source, damage);
		}

		if (transition > 0) {
			return false;
		}

		double amount = damage * damageScale;

		if (isShielded()) {
			amount *= Mth.clamp(CitadelConfig.get().dragon.shieldDamageTaken, 0, 1);

			if (tickCount % 4 == 0) {
				Assault.particles(level, ParticleTypes.ENCHANTED_HIT, part.position().add(0, 1, 0), 14, 1.2, 0.3);
				Assault.sound(level, position(), SoundEvents.AMETHYST_BLOCK_HIT, 4, 0.6F);
			}
		}

		double limit = CitadelConfig.get().bosses.maxDamagePerHit;

		if (limit > 0 && limit < 1) {
			amount = Math.min(amount, getMaxHealth() * limit);
		}

		return super.hurt(level, part, source, (float) amount);
	}

	/** For {@code /citadels defeat_dragon} and tests: the normal death, as if the last hit had landed. */
	public void startDying() {
		transition = 0;
		setHealth(1);
		getPhaseManager().setPhase(EnderDragonPhase.DYING);
	}

	@Override
	protected void tickDeath() {
		super.tickDeath();

		if (dragonDeathTime >= 200 && !rewarded && level() instanceof ServerLevel level) {
			rewarded = true;
			Assault.dismissMinions(level, position());
			DragonReplacer.onDefeated(level, this);
		}
	}

	/** Every player in the End gets their own share, so nothing falls into the exit portal. */
	void giveLoot(ServerLevel level, ServerPlayer player) {
		ResourceKey<LootTable> table = ResourceKey.create(Registries.LOOT_TABLE, ShatteredCitadels.id("entities/awakened_dragon"));
		DamageSource source = level.damageSources().playerAttack(player);

		dropFromLootTable(level, source, true, table, stack -> {
			if (!player.addItem(stack)) {
				player.drop(stack, false);
			}
		});
	}

	// ---------------------------------------------------------------- saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("stage", stage.ordinal());
		output.putDouble("damage_scale", damageScale);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enter(Stage.values()[Mth.clamp(input.getIntOr("stage", 0), 0, Stage.values().length - 1)]);
		damageScale = input.getDoubleOr("damage_scale", 1);
	}
}
