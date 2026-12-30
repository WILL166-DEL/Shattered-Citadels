package dev.shatteredcitadels.dragon;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.Assault;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.mixin.EnderDragonFightAccessor;
import dev.shatteredcitadels.progress.Announcer;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.progress.KillTracker;
import dev.shatteredcitadels.registry.ModEntities;

/**
 * Puts the Awakened Dragon into the End's own dragon fight.
 *
 * <p>Vanilla first creates its dragon as usual; a moment later it is swapped here. That way one rule covers every case: a new
 * End, a dragon that was already there before the gate opened, a dragon called back with crystals, and an old world where the
 * vanilla dragon is long dead.
 */
public final class DragonReplacer {
	private DragonReplacer() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0) {
				check(server);
			}
		});
	}

	private static void check(MinecraftServer server) {
		ServerLevel end = server.getLevel(Level.END);

		if (end == null || end.players().isEmpty() || !shouldAwaken(server)) {
			return;
		}

		EnderDragonFight fight = end.getDragonFight();

		if (fight == null) {
			return;
		}

		EnderDragonFightAccessor access = (EnderDragonFightAccessor) fight;

		if (access.shatteredcitadels$needsStateScanning() || !access.shatteredcitadels$isArenaLoaded()) {
			return;
		}

		boolean slainBefore = KillTracker.get(server).anyDragonSlain();
		List<? extends EnderDragon> dragons = end.getDragons();

		if (dragons.isEmpty()) {
			// The vanilla dragon was killed before this mod had its say.
			if (!slainBefore && access.shatteredcitadels$isDragonKilled() && access.shatteredcitadels$respawnStage() == null) {
				spawn(end, null);
			}

			return;
		}

		EnderDragon dragon = dragons.getFirst();

		if (!(dragon instanceof AwakenedDragon) && dragon.isAlive() && dragon.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.DYING
				&& (!slainBefore || CitadelConfig.get().dragon.awakenRespawnedDragons)) {
			spawn(end, dragon);
		}
	}

	private static boolean shouldAwaken(MinecraftServer server) {
		CitadelConfig.Dragon rules = CitadelConfig.get().dragon;
		return rules.replaceVanillaDragon && (!rules.onlyAfterGate || EndGate.isOpenForAnyone(server));
	}

	/** Creates the Awakened Dragon, in place of {@code old} if there is one. Null if this End has no dragon fight. */
	public static @Nullable AwakenedDragon spawn(ServerLevel end, @Nullable EnderDragon old) {
		EnderDragonFight fight = end.getDragonFight();
		AwakenedDragon dragon = fight == null ? null : ModEntities.AWAKENED_DRAGON.create(end, EntitySpawnReason.EVENT);

		if (dragon == null) {
			return null;
		}

		EnderDragonFightAccessor access = (EnderDragonFightAccessor) fight;
		Vec3 at = old == null ? new Vec3(0, EnderDragonFight.DRAGON_SPAWN_Y, 0) : old.position();
		dragon.setDragonFight(fight);
		dragon.setFightOrigin(old == null ? BlockPos.ZERO : old.getFightOrigin());
		dragon.getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
		dragon.snapTo(at.x, at.y, at.z, old == null ? 0 : old.getYRot(), 0);
		dragon.prepare(end.getPlayers(Assault::isFairTarget).size());

		if (old != null) {
			old.discard();
		} else if (access.shatteredcitadels$isDragonKilled()) {
			// The way out closes again until this one is dead.
			access.shatteredcitadels$spawnExitPortal(false);
		}

		access.shatteredcitadels$setDragonUuid(dragon.getUUID());
		access.shatteredcitadels$setDragonKilled(false);
		fight.setDirty();
		end.addFreshEntity(dragon);
		dragon.restoreCrystals(end, 1);

		MinecraftServer server = end.getServer();
		Announcer.sound(server, SoundEvents.ENDER_DRAGON_GROWL, 1, 0.5F);
		Announcer.title(server, Component.translatable("entity.shatteredcitadels.awakened_dragon").withStyle(ChatFormatting.LIGHT_PURPLE),
				Component.translatable("title.shatteredcitadels.dragon.sub"));
		return dragon;
	}

	static void onDefeated(ServerLevel end, AwakenedDragon dragon) {
		MinecraftServer server = end.getServer();
		KillTracker tracker = KillTracker.get(server);
		Set<ServerPlayer> winners = end.players().stream().filter(player -> !player.isSpectator()).collect(Collectors.toSet());

		for (ServerPlayer player : winners) {
			tracker.setDragonSlain(EndGate.groupOf(player), true);
			dragon.giveLoot(end, player);
			grantFreeTheEnd(server, player);
		}

		if (winners.isEmpty()) {
			tracker.setDragonSlain(EndGate.WORLD, true);
		}

		Announcer.chat(server, Component.translatable("message.shatteredcitadels.dragon.defeated").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}

	/** The vanilla advancement only knows the vanilla dragon. */
	private static void grantFreeTheEnd(MinecraftServer server, ServerPlayer player) {
		AdvancementHolder advancement = server.getAdvancements().get(Identifier.withDefaultNamespace("end/kill_dragon"));

		if (advancement != null) {
			for (String criterion : player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) {
				player.getAdvancements().award(advancement, criterion);
			}
		}
	}
}
