package dev.shatteredcitadels.map;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.config.CitadelConfig;

/**
 * Finds every citadel around the players. The world is divided into cells with at most one citadel each; the cells are asked one
 * after the other, nearest first, and the world generator answers in the background.
 */
public final class CitadelAtlas {
	public record Site(BossKind kind, int x, int z) {
	}

	/** S2C: newly found citadels. The client keeps them. */
	public record Payload(Identifier dimension, List<Site> sites) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(ShatteredCitadels.id("citadel_sites"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = CustomPacketPayload.codec(Payload::write, Payload::new);

		private Payload(FriendlyByteBuf buf) {
			this(buf.readIdentifier(), buf.readList(b -> new Site(b.readEnum(BossKind.class), b.readInt(), b.readInt())));
		}

		private void write(FriendlyByteBuf buf) {
			buf.writeIdentifier(dimension);
			buf.writeCollection(sites, (b, site) -> {
				b.writeEnum(site.kind);
				b.writeInt(site.x);
				b.writeInt(site.z);
			});
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private record Cell(ResourceKey<net.minecraft.world.level.Level> dimension, int x, int z) {
	}

	/** Cells in every direction that are always shown: about 4000 blocks. */
	private static final int RINGS = 9;
	/** Rare citadels may be further away. */
	private static final int MAX_RINGS = 26;
	private static final int AT_ONCE = 4;
	private static final Object EMPTY = new Object();
	/** Cell to its citadel, or to {@link #EMPTY}. Server thread only. */
	private static final Map<Cell, Object> KNOWN = new HashMap<>();
	private static final Set<Cell> ASKED = new java.util.HashSet<>();
	private static final Map<UUID, Set<Cell>> SENT = new HashMap<>();
	private static boolean open;

	private CitadelAtlas() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> open = true);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			open = false;
			KNOWN.clear();
			ASKED.clear();
			SENT.clear();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> SENT.remove(listener.getPlayer().getUUID()));
	}

	private static @Nullable RandomSpreadStructurePlacement placement(ServerLevel level) {
		StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(ShatteredCitadels.id("citadels"));

		if (set == null || !level.structureManager().shouldGenerateStructures() || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
			return null;
		}

		// Only in dimensions where citadels can stand at all.
		boolean possible = level.getChunkSource().getGeneratorState().possibleStructureSets().stream().anyMatch(holder -> holder.value() == set);
		return possible ? spread : null;
	}

	/** Called every few ticks for each player with a map. Returns the nearest known citadel of every kind. */
	static Map<BossKind, Site> update(ServerPlayer player) {
		Map<BossKind, Site> nearest = new EnumMap<>(BossKind.class);
		ServerLevel level = player.level();
		RandomSpreadStructurePlacement placement = placement(level);

		if (!open || placement == null) {
			return nearest;
		}

		Set<BossKind> wanted = EnumSet.allOf(BossKind.class);

		if (!CitadelConfig.get().gate.extraBossEnabled) {
			wanted.remove(BossKind.WORLD_SHATTERER);
		}

		Set<Cell> sent = SENT.computeIfAbsent(player.getUUID(), id -> new java.util.HashSet<>());
		List<Site> news = new ArrayList<>();
		int cellX = Math.floorDiv(player.getBlockX() >> 4, placement.spacing());
		int cellZ = Math.floorDiv(player.getBlockZ() >> 4, placement.spacing());

		for (int ring = 0; ring <= MAX_RINGS; ring++) {
			if (ring > RINGS && nearest.keySet().containsAll(wanted)) {
				break;
			}

			boolean complete = true;

			for (int x = -ring; x <= ring; x++) {
				for (int z = -ring; z <= ring; z += Math.abs(x) == ring || ring == 0 ? 1 : 2 * ring) {
					Cell cell = new Cell(level.dimension(), cellX + x, cellZ + z);
					Object known = KNOWN.get(cell);

					if (known == null) {
						complete = false;
						ask(level, placement, cell);
					} else if (known instanceof Site site && wanted.contains(site.kind)) {
						if (sent.add(cell)) {
							news.add(site);
						}

						nearest.merge(site.kind, site, (a, b) -> distance(a, player) <= distance(b, player) ? a : b);
					}
				}
			}

			if (!complete && ASKED.size() >= AT_ONCE) {
				break;
			}
		}

		if (!news.isEmpty()) {
			ServerPlayNetworking.send(player, new Payload(level.dimension().identifier(), news));
		}

		return nearest;
	}

	private static double distance(Site site, ServerPlayer player) {
		return Math.hypot(site.x - player.getX(), site.z - player.getZ());
	}

	private static void ask(ServerLevel level, RandomSpreadStructurePlacement placement, Cell cell) {
		if (ASKED.size() >= AT_ONCE || !ASKED.add(cell)) {
			return;
		}

		MinecraftServer server = level.getServer();
		ChunkPos at = placement.getPotentialStructureChunk(level.getSeed(), cell.x * placement.spacing(), cell.z * placement.spacing());
		level.getChunkSource().getChunkFuture(at.x(), at.z(), ChunkStatus.STRUCTURE_STARTS, true).whenComplete((result, error) -> server.execute(() -> {
			ASKED.remove(cell);

			if (!open) {
				return;
			}

			ChunkAccess chunk = result == null ? null : result.orElse(null);

			if (chunk != null) {
				KNOWN.put(cell, read(level, chunk));
			}
		}));
	}

	private static Object read(ServerLevel level, ChunkAccess chunk) {
		Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);

		for (Map.Entry<Structure, StructureStart> entry : chunk.getAllStarts().entrySet()) {
			Identifier id = structures.getKey(entry.getKey());

			if (id != null && id.getNamespace().equals(ShatteredCitadels.MOD_ID) && entry.getValue().isValid()) {
				BossKind kind = BossKind.byId(id.getPath());

				if (kind != null) {
					BlockPos centre = entry.getValue().getBoundingBox().getCenter();
					return new Site(kind, centre.getX(), centre.getZ());
				}
			}
		}

		return EMPTY;
	}

	/** A changed dimension: the client has forgotten everything. */
	static void forget(ServerPlayer player) {
		SENT.remove(player.getUUID());
	}

	public static int known() {
		return (int) KNOWN.values().stream().filter(value -> value instanceof Site).count();
	}
}
