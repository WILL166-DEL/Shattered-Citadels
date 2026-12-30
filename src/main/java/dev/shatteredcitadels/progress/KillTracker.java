package dev.shatteredcitadels.progress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;

/**
 * Which group has beaten which boss. Saved with the overworld, so it survives restarts and is shared by all dimensions.
 * A group is the whole world, or a team, depending on {@code gate.scope} (see {@link EndGate#groupOf}).
 */
public final class KillTracker extends SavedData {
	/** Progress of one group. */
	public static final class Progress {
		private static final Codec<Progress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.listOf().optionalFieldOf("kills", List.of()).forGetter(progress -> List.copyOf(progress.kills)),
				Codec.BOOL.optionalFieldOf("gate_open", false).forGetter(progress -> progress.gateOpen),
				Codec.BOOL.optionalFieldOf("dragon_slain", false).forGetter(progress -> progress.dragonSlain)
		).apply(instance, Progress::new));

		private final Set<String> kills = new LinkedHashSet<>();
		private boolean gateOpen;
		private boolean dragonSlain;

		private Progress() {
		}

		private Progress(List<String> kills, boolean gateOpen, boolean dragonSlain) {
			this.kills.addAll(kills);
			this.gateOpen = gateOpen;
			this.dragonSlain = dragonSlain;
		}

		public boolean has(BossKind kind) {
			return kills.contains(kind.id());
		}

		public boolean gateOpen() {
			return gateOpen;
		}

		public boolean dragonSlain() {
			return dragonSlain;
		}
	}

	/** A portal that is still opening. Saved, so closing the game during the ritual does not lose it. */
	public record Ritual(GlobalPos place, int ticks) {
		private static final Codec<Ritual> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				GlobalPos.CODEC.fieldOf("place").forGetter(Ritual::place),
				Codec.INT.fieldOf("ticks").forGetter(Ritual::ticks)
		).apply(instance, Ritual::new));
	}

	private static final Codec<KillTracker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(Codec.STRING, Progress.CODEC).optionalFieldOf("groups", Map.of()).forGetter(tracker -> tracker.groups),
			Ritual.CODEC.listOf().optionalFieldOf("rituals", List.of()).forGetter(tracker -> tracker.rituals),
			GlobalPos.CODEC.listOf().optionalFieldOf("portals", List.of()).forGetter(tracker -> tracker.portals)
	).apply(instance, KillTracker::new));

	public static final SavedDataType<KillTracker> TYPE = new SavedDataType<>(ShatteredCitadels.id("progress"), KillTracker::new, CODEC, null);

	private final Map<String, Progress> groups = new HashMap<>();
	private final List<Ritual> rituals = new ArrayList<>();
	private final List<GlobalPos> portals = new ArrayList<>();

	public KillTracker() {
	}

	private KillTracker(Map<String, Progress> groups, List<Ritual> rituals, List<GlobalPos> portals) {
		this.groups.putAll(groups);
		this.rituals.addAll(rituals);
		this.portals.addAll(portals);
	}

	public static KillTracker get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public Progress progress(String group) {
		return groups.computeIfAbsent(group, name -> new Progress());
	}

	public Map<String, Progress> groups() {
		return groups;
	}

	/** @return true if this changed anything */
	public boolean setKill(String group, BossKind kind, boolean killed) {
		Progress progress = progress(group);
		boolean changed = killed ? progress.kills.add(kind.id()) : progress.kills.remove(kind.id());

		if (!killed) {
			progress.gateOpen = false;
		}

		setDirty();
		return changed;
	}

	public void openGate(String group) {
		progress(group).gateOpen = true;
		setDirty();
	}

	public void setDragonSlain(String group, boolean slain) {
		progress(group).dragonSlain = slain;
		setDirty();
	}

	public boolean anyDragonSlain() {
		return groups.values().stream().anyMatch(Progress::dragonSlain);
	}

	public List<GlobalPos> portals() {
		return portals;
	}

	public void addPortal(GlobalPos portal) {
		if (!portals.contains(portal)) {
			portals.add(portal);
			setDirty();
		}
	}

	public void reset() {
		groups.clear();
		portals.clear();
		rituals.clear();
		setDirty();
	}

	List<Ritual> rituals() {
		return rituals;
	}

	void setRituals(List<Ritual> next) {
		rituals.clear();
		rituals.addAll(next);
		setDirty();
	}
}
