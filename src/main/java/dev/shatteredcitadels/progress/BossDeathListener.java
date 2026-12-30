package dev.shatteredcitadels.progress;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;

/** Counts a dead boss for everyone who fought it, and starts the portal ritual on the spot when it was the last one needed. */
public final class BossDeathListener {
	private BossDeathListener() {
	}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof CitadelBoss boss && boss.level() instanceof ServerLevel level) {
				onBossDeath(level, boss);
			}
		});
	}

	private static void onBossDeath(ServerLevel level, CitadelBoss boss) {
		MinecraftServer server = level.getServer();
		KillTracker tracker = KillTracker.get(server);
		boolean openPortal = false;

		for (String group : groupsOf(server, boss.fighters())) {
			KillTracker.Progress progress = tracker.progress(group);
			boolean wasOpen = progress.gateOpen() || EndGate.requirementsMet(progress);
			tracker.setKill(group, boss.kind(), true);

			if (!wasOpen && EndGate.requirementsMet(progress)) {
				tracker.openGate(group);
				openPortal = true;
			}

			announce(server, boss.kind(), progress);
		}

		if (openPortal) {
			EndPortalRitual.begin(level, boss.blockPosition());
		}
	}

	private static Set<String> groupsOf(MinecraftServer server, Set<UUID> fighters) {
		Set<String> groups = new LinkedHashSet<>();

		for (UUID id : fighters) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);

			if (player != null) {
				groups.add(EndGate.groupOf(player));
			}
		}

		// Killed by a command with nobody around: still counts for a shared world.
		if (groups.isEmpty()) {
			groups.add(EndGate.WORLD);
		}

		return groups;
	}

	private static void announce(MinecraftServer server, BossKind kind, KillTracker.Progress progress) {
		int done = EndGate.countedKills(progress);
		int needed = EndGate.neededKills();
		Component message = EndGate.required().contains(kind)
				? Component.translatable("message.shatteredcitadels.slain", kind.displayName(), Math.min(done, needed), needed)
				: Component.translatable("message.shatteredcitadels.slain_optional", kind.displayName());
		Announcer.chat(server, message.copy().withStyle(ChatFormatting.LIGHT_PURPLE));
		Announcer.sound(server, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 0.8F);
	}
}
