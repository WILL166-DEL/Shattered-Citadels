package dev.shatteredcitadels.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.progress.KillTracker;

/** What only the server knows and the map wants to show: citadels, opened portals and players far away. */
public final class MapMarkers {
	public enum Type {
		CITADEL, CITADEL_CLEARED, PORTAL, PLAYER
	}

	public record Marker(Type type, int x, int z, String label) {
	}

	/** S2C, once a second or so, only to players with a map. */
	public record Payload(List<Marker> markers) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(ShatteredCitadels.id("map_markers"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = CustomPacketPayload.codec(Payload::write, Payload::new);

		private Payload(FriendlyByteBuf buf) {
			this(buf.readList(b -> new Marker(b.readEnum(MapMarkers.Type.class), b.readInt(), b.readInt(), b.readUtf(64))));
		}

		private void write(FriendlyByteBuf buf) {
			buf.writeCollection(markers, (b, marker) -> {
				b.writeEnum(marker.type);
				b.writeInt(marker.x);
				b.writeInt(marker.z);
				b.writeUtf(marker.label, 64);
			});
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** C2S: the button on the map screen. */
	public record UnequipPayload() implements CustomPacketPayload {
		public static final Type<UnequipPayload> TYPE = new Type<>(ShatteredCitadels.id("unequip_wristband"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UnequipPayload> CODEC = StreamCodec.unit(new UnequipPayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private record Search(BossKind kind, int cellX, int cellZ) {
	}

	private static final int CELL = 1024;
	/** In structure spacings of 28 chunks, so about 4500 blocks. */
	private static final int SEARCH_RADIUS = 10;
	/** Looking for a structure is slow, so each part of the world is searched once and the answer is kept. */
	private static final Map<Search, Optional<BlockPos>> FOUND = new HashMap<>();

	private MapMarkers() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UnequipPayload.TYPE, UnequipPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(UnequipPayload.TYPE, (payload, context) -> MapGear.unequip(context.player()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FOUND.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 30 == 0) {
				tick(server);
			}
		});
	}

	private static void tick(MinecraftServer server) {
		boolean maySearch = true;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (MapGear.access(player) == MapGear.Access.NONE || !ServerPlayNetworking.canSend(player, Payload.TYPE)) {
				continue;
			}

			List<Marker> markers = new ArrayList<>();

			if (CitadelConfig.get().map.showCitadels && player.level().dimension() == Level.OVERWORLD) {
				maySearch = addCitadels(player, markers, maySearch);
			}

			for (GlobalPos portal : KillTracker.get(server).portals()) {
				if (portal.dimension() == player.level().dimension()) {
					markers.add(new Marker(Type.PORTAL, portal.pos().getX(), portal.pos().getZ(), "marker.shatteredcitadels.portal"));
				}
			}

			if (CitadelConfig.get().map.showPlayers) {
				for (ServerPlayer other : player.level().players()) {
					if (other != player && !other.isSpectator() && !other.isInvisible()) {
						String name = other.getScoreboardName();
						markers.add(new Marker(Type.PLAYER, other.getBlockX(), other.getBlockZ(), name.substring(0, Math.min(64, name.length()))));
					}
				}
			}

			ServerPlayNetworking.send(player, new Payload(markers));
		}
	}

	/** At most one new search per call, so that the server never stops for long. */
	private static boolean addCitadels(ServerPlayer player, List<Marker> markers, boolean maySearch) {
		ServerLevel level = player.level();

		for (BossKind kind : BossKind.values()) {
			if (kind == BossKind.WORLD_SHATTERER && !CitadelConfig.get().gate.extraBossEnabled) {
				continue;
			}

			Search search = new Search(kind, Math.floorDiv(player.getBlockX(), CELL), Math.floorDiv(player.getBlockZ(), CELL));
			Optional<BlockPos> found = FOUND.get(search);

			if (found == null) {
				if (!maySearch) {
					continue;
				}

				maySearch = false;
				BlockPos centre = new BlockPos(search.cellX * CELL + CELL / 2, 64, search.cellZ * CELL + CELL / 2);
				found = Optional.ofNullable(level.findNearestMapStructure(TagKey.create(Registries.STRUCTURE, ShatteredCitadels.id(kind.id())), centre, SEARCH_RADIUS, false));
				FOUND.put(search, found);
			}

			found.ifPresent(pos -> markers.add(new Marker(EndGate.hasBeaten(player, kind) ? Type.CITADEL_CLEARED : Type.CITADEL,
					pos.getX(), pos.getZ(), "citadel.shatteredcitadels." + kind.id())));
		}

		return maySearch;
	}

	public static Component label(Marker marker) {
		return marker.type == Type.PLAYER ? Component.literal(marker.label) : Component.translatable(marker.label);
	}
}
