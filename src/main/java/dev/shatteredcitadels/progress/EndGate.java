package dev.shatteredcitadels.progress;

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.config.CitadelConfig;

/** The rules for when the End opens. */
public final class EndGate {
	public static final String WORLD = "world";

	private EndGate() {
	}

	/** Players in one group share their kills. */
	public static String groupOf(ServerPlayer player) {
		if (!CitadelConfig.get().gate.scope.equalsIgnoreCase("team")) {
			return WORLD;
		}

		return player.getTeam() != null ? "team:" + player.getTeam().getName() : "player:" + player.getStringUUID();
	}

	public static Set<BossKind> required() {
		CitadelConfig.Gate gate = CitadelConfig.get().gate;
		Set<BossKind> required = new LinkedHashSet<>();

		for (String id : gate.requiredBosses) {
			BossKind kind = BossKind.byId(id);

			if (kind != null) {
				required.add(kind);
			}
		}

		if (gate.extraBossEnabled && gate.extraBossRequired) {
			required.add(BossKind.WORLD_SHATTERER);
		}

		return required;
	}

	public static int neededKills() {
		int all = required().size();
		int count = CitadelConfig.get().gate.requiredCount;
		return count > 0 ? Math.min(count, all) : all;
	}

	public static int countedKills(KillTracker.Progress progress) {
		return (int) required().stream().filter(progress::has).count();
	}

	public static boolean requirementsMet(KillTracker.Progress progress) {
		boolean extraMissing = CitadelConfig.get().gate.extraBossEnabled && CitadelConfig.get().gate.extraBossRequired && !progress.has(BossKind.WORLD_SHATTERER);
		return !extraMissing && countedKills(progress) >= neededKills();
	}

	public static boolean isOpen(MinecraftServer server, String group) {
		KillTracker.Progress progress = KillTracker.get(server).progress(group);
		return progress.gateOpen() || requirementsMet(progress);
	}

	public static boolean isOpenForAnyone(MinecraftServer server) {
		return KillTracker.get(server).groups().values().stream().anyMatch(progress -> progress.gateOpen() || requirementsMet(progress));
	}

	public static boolean mayEnterEnd(ServerPlayer player) {
		return !CitadelConfig.get().gate.lockEndUntilCleared || isOpen(player.level().getServer(), groupOf(player));
	}

	public static boolean hasBeaten(ServerPlayer player, BossKind kind) {
		return KillTracker.get(player.level().getServer()).progress(groupOf(player)).has(kind);
	}

	/** Null if this boss may be called now, otherwise the reason why not. */
	public static @Nullable Component whyAsleep(BossKind kind, ServerPlayer player) {
		CitadelConfig.Gate gate = CitadelConfig.get().gate;

		if (kind == BossKind.WORLD_SHATTERER && !gate.extraBossEnabled) {
			return Component.translatable("message.shatteredcitadels.disabled");
		}

		if (kind == BossKind.ABYSSAL_MONOLITH && gate.finalBossMustBeLast) {
			for (BossKind other : required()) {
				if (other != kind && !hasBeaten(player, other)) {
					return Component.translatable("message.shatteredcitadels.not_yet", other.displayName());
				}
			}
		}

		return null;
	}
}
