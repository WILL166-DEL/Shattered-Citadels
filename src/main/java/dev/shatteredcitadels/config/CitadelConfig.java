package dev.shatteredcitadels.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;

/** {@code config/shatteredcitadels.json}. Read by the server only; {@code /citadels reload} reads it again. */
public final class CitadelConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static CitadelConfig current = new CitadelConfig();

	public Bosses bosses = new Bosses();
	public Destruction destruction = new Destruction();
	public Gate gate = new Gate();
	public Portal portal = new Portal();
	public Arena arena = new Arena();
	public Dragon dragon = new Dragon();
	public CyberMap map = new CyberMap();

	public static final class Bosses {
		public double healthMultiplier = 1.0;
		public double damageMultiplier = 1.0;
		/** Extra health for every fighter after the first: 0.5 = +50% each. */
		public double healthPerExtraPlayer = 0.5;
		/** The most a single hit can take, as a share of full health. 1.0 turns the limit off. */
		public double maxDamagePerHit = 0.08;
		/** Pause between attacks. Lower is harder. */
		public double attackCooldownMultiplier = 1.0;
		public int maxMinions = 8;
		/** A fight ends and the seal re-arms when nobody has been near for this long. */
		public int resetAfterSecondsAlone = 30;
		public Map<String, Stats> perBoss = defaultStats();
	}

	public static final class Stats {
		public double health;
		public double damageMultiplier = 1.0;

		Stats(double health) {
			this.health = health;
		}
	}

	public static final class Destruction {
		/** Master switch. False = no boss changes any block (visual effects stay). */
		public boolean enabled = true;
		/** Also obey the vanilla mobGriefing game rule. */
		public boolean respectMobGriefing = true;
		/** Only break blocks inside the boss's own arena. */
		public boolean onlyInsideArena = true;
		public int arenaRadius = 40;
		/** Blocks harder than this survive. Stone 1.5, deepslate 3, obsidian 50. */
		public double maxHardness = 50;
		/** Bosses never dig deeper than this below the arena floor, so nobody ends up at the bottom of a shaft. */
		public int maxDepth = 5;
		public int maxBlocksPerTick = 160;
		/** Share of broken blocks that fly up as falling debris. */
		public double debrisChance = 0.18;
		public boolean leaveFireAndMagma = true;
	}

	public static final class Gate {
		/** "world" = everyone shares one tally, "team" = each scoreboard team (or teamless player) has its own. */
		public String scope = "world";
		public List<String> requiredBosses = new ArrayList<>(List.of("bastion_colossus", "caldera_forgemaster", "storm_herald", "abyssal_monolith"));
		/** How many of the required bosses are needed. 0 = all of them. */
		public int requiredCount = 0;
		/** Is there a hidden fifth citadel with the World Shatterer? */
		public boolean extraBossEnabled = true;
		/** Must the World Shatterer die too before the End opens? */
		public boolean extraBossRequired = false;
		/** True = the Abyssal Monolith only wakes once the other required bosses are dead, so it is always the last. */
		public boolean finalBossMustBeLast = false;
		/** True = End portals do nothing until the citadels have fallen, so strongholds cannot be used to skip them. */
		public boolean lockEndUntilCleared = true;
	}

	public static final class Portal {
		/** Radius of ground that is made safe around the portal. */
		public int safetyRadius = 5;
		public int ritualSeconds = 8;
		/** A boss that dies in the air opens the portal on the ground below, if there is any within this many blocks. */
		public int snapToGroundWithin = 16;
	}

	public static final class Arena {
		public int triggerRadius = 14;
		public int summonSeconds = 4;
	}

	public static final class CyberMap {
		/** Everyone gets a Cybernetic Map the first time they join. */
		public boolean giveOnFirstJoin = true;
		/** And a new one after dying, if they have none left. */
		public boolean giveOnRespawn = true;
		/** Show land that nobody has visited yet. false = only explored land. */
		public boolean showWholeWorld = true;
		/** Show the citadels on the map. */
		public boolean showCitadels = true;
		public boolean showPlayers = true;
	}

	public static final class Dragon {
		public boolean replaceVanillaDragon = true;
		public boolean onlyAfterGate = true;
		/** Dragons brought back with end crystals are Awakened too. */
		public boolean awakenRespawnedDragons = true;
		public double health = 800;
		public double damageMultiplier = 1.0;
		public double shieldDamageTaken = 0.2;
		public int minionsPerWave = 4;
	}

	private static Map<String, Stats> defaultStats() {
		Map<String, Stats> map = new LinkedHashMap<>();

		for (BossKind kind : BossKind.values()) {
			map.put(kind.id(), new Stats(kind.defaultHealth));
		}

		return map;
	}

	public static CitadelConfig get() {
		return current;
	}

	public Stats stats(BossKind kind) {
		return bosses.perBoss.computeIfAbsent(kind.id(), id -> new Stats(kind.defaultHealth));
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(ShatteredCitadels.MOD_ID + ".json");
	}

	/** Missing entries keep their defaults and are written back. A broken file is reported and left alone. */
	public static boolean load() {
		Path path = path();

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				CitadelConfig loaded = GSON.fromJson(reader, CitadelConfig.class);
				current = loaded == null ? new CitadelConfig() : loaded.repaired();
			} catch (IOException | JsonParseException e) {
				ShatteredCitadels.LOGGER.error("Could not read {}. Keeping the current settings", path, e);
				return false;
			}
		}

		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(current));
		} catch (IOException e) {
			ShatteredCitadels.LOGGER.warn("Could not write {}", path, e);
		}

		return true;
	}

	private CitadelConfig repaired() {
		CitadelConfig defaults = new CitadelConfig();
		bosses = bosses == null ? defaults.bosses : bosses;
		bosses.perBoss = bosses.perBoss == null ? defaults.bosses.perBoss : bosses.perBoss;
		bosses.perBoss.values().removeIf(stats -> stats == null || stats.health <= 0);
		defaults.bosses.perBoss.forEach(bosses.perBoss::putIfAbsent);
		destruction = destruction == null ? defaults.destruction : destruction;
		gate = gate == null ? defaults.gate : gate;
		gate.requiredBosses = gate.requiredBosses == null ? defaults.gate.requiredBosses : gate.requiredBosses;
		gate.scope = gate.scope == null ? defaults.gate.scope : gate.scope;
		portal = portal == null ? defaults.portal : portal;
		arena = arena == null ? defaults.arena : arena;
		dragon = dragon == null ? defaults.dragon : dragon;
		map = map == null ? defaults.map : map;
		return this;
	}
}
