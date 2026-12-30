package dev.shatteredcitadels.block;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.Assault;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.registry.ModBlocks;

public class CitadelSealBlockEntity extends BlockEntity {
	private int summonTicks;
	private int missingTicks;
	private @Nullable UUID boss;

	public CitadelSealBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.SEAL_ENTITY, pos, state);
	}

	private BossKind kind() {
		return getBlockState().getValue(CitadelSealBlock.BOSS);
	}

	private void setState(CitadelSealBlock.State state) {
		if (level != null && getBlockState().getValue(CitadelSealBlock.STATE) != state) {
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(CitadelSealBlock.STATE, state));
		}

		setChanged();
	}

	/** Nobody won: ready for the next attempt. */
	public void rearm() {
		boss = null;
		summonTicks = 0;
		setState(CitadelSealBlock.State.DORMANT);
	}

	public void markCleared() {
		boss = null;
		setState(CitadelSealBlock.State.CLEARED);
	}

	public void rematch() {
		rearm();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CitadelSealBlockEntity seal) {
		if (level instanceof ServerLevel serverLevel) {
			switch (state.getValue(CitadelSealBlock.STATE)) {
				case DORMANT -> seal.waitForPlayers(serverLevel);
				case ACTIVE -> seal.watchBoss(serverLevel);
				case CLEARED -> seal.waitForNewcomers(serverLevel);
			}
		}
	}

	private List<ServerPlayer> playersNearby(ServerLevel level) {
		double radius = CitadelConfig.get().arena.triggerRadius;
		Vec3 middle = Vec3.atCenterOf(worldPosition);
		return level.getPlayers(player -> Assault.isFairTarget(player) && player.distanceToSqr(middle) < radius * radius);
	}

	private void waitForPlayers(ServerLevel level) {
		if (summonTicks == 0 && level.getGameTime() % 10 != 0) {
			return;
		}

		List<ServerPlayer> players = playersNearby(level);

		if (players.isEmpty()) {
			summonTicks = 0;
			return;
		}

		Component refusal = level.getDifficulty() == Difficulty.PEACEFUL ? Component.translatable("message.shatteredcitadels.peaceful")
				: EndGate.whyAsleep(kind(), players.getFirst());

		if (refusal != null) {
			players.forEach(player -> player.sendOverlayMessage(refusal));
			return;
		}

		Vec3 top = Vec3.atBottomCenterOf(worldPosition.above());
		int needed = Math.max(1, CitadelConfig.get().arena.summonSeconds * 20);

		if (summonTicks == 0) {
			Component warning = Component.translatable("message.shatteredcitadels.awakening", kind().displayName());
			players.forEach(player -> player.sendOverlayMessage(warning));
			Assault.sound(level, top, SoundEvents.BEACON_ACTIVATE, 3, 0.5F);
		}

		double progress = (double) summonTicks / needed;

		for (int i = 0; i < 3; i++) {
			double angle = summonTicks * 0.3 + i * Mth.TWO_PI / 3;
			double radius = 5 * (1 - progress);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, true, false, top.x + Math.cos(angle) * radius, top.y + progress * 4, top.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}

		if (++summonTicks >= needed) {
			CitadelBoss summoned = CitadelBoss.summon(level, kind(), top.add(0, kind().flying ? 2 : 0, 0), worldPosition);
			summonTicks = 0;

			if (summoned != null) {
				boss = summoned.getUUID();
				missingTicks = 0;
				setState(CitadelSealBlock.State.ACTIVE);
			}
		}
	}

	private void watchBoss(ServerLevel level) {
		// The boss reports its own end. This only catches a boss that was removed in some other way.
		if (level.getGameTime() % 20 != 0) {
			return;
		}

		missingTicks = boss != null && level.getEntity(boss) != null ? 0 : missingTicks + 1;

		if (missingTicks > 10) {
			rearm();
		}
	}

	/** Another team, or a world whose progress was reset, gets its own fight. */
	private void waitForNewcomers(ServerLevel level) {
		if (level.getGameTime() % 40 == 0 && playersNearby(level).stream().anyMatch(player -> !EndGate.hasBeaten(player, kind()))) {
			rearm();
		}
	}


	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("boss", UUIDUtil.CODEC, boss);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		boss = input.read("boss", UUIDUtil.CODEC).orElse(null);
	}
}
