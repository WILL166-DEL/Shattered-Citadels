package dev.shatteredcitadels.boss;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * One attack.
 *
 * @param pose what the model does
 * @param windup ticks of warning before it lands
 * @param duration ticks from start to finish
 * @param minRange how far the target must be at least
 * @param maxRange how far the target may be at most
 * @param minPhase 1 = always, 2 = below two thirds of health, 3 = below one third
 */
public record Move(String id, Pose pose, int windup, int duration, int weight, double minRange, double maxRange, int minPhase, Action action) {
	public enum Pose {
		SLAM, THROW, SWEEP, CAST, CHARGE, ROAR, LEAP, SWIPE, SPIN, DIVE,
		/** Climbing out of the ground when the boss is called. */
		EMERGE,
		/** Between two phases. */
		ENRAGE
	}

	@FunctionalInterface
	public interface Action {
		/** Runs on the server every tick of the attack, {@code t} counting up from 1. */
		void tick(CitadelBoss boss, ServerLevel level, LivingEntity target, int t);
	}
}
