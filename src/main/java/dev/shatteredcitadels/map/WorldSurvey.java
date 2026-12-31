package dev.shatteredcitadels.map;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.MapColor;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.config.CitadelConfig;

/**
 * Land nobody has visited yet. The seed already decides what it looks like, so it can be worked out without generating a single
 * chunk. That happens on two threads of its own; the game never waits for it.
 */
public final class WorldSurvey {
	/** Samples along one side of a tile. */
	public static final int SIDE = 32;
	public static final int MAX_STEP = 256;
	private static final int MAX_WAITING = 160;
	private static final int MAX_CACHED = 3000;
	/** Under a roof, the map shows the first floor below this height. */
	private static final int BELOW_ROOF = 100;
	private static final int CELL = 8;

	/** C2S: please draw these tiles of the dimension I am in. One sample every "step" blocks. */
	public record Request(int step, List<Long> tiles) implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(ShatteredCitadels.id("survey_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = CustomPacketPayload.codec(Request::write, Request::new);

		private Request(FriendlyByteBuf buf) {
			this(buf.readVarInt(), buf.readList(FriendlyByteBuf::readLong));
		}

		private void write(FriendlyByteBuf buf) {
			buf.writeVarInt(step);
			buf.writeCollection(tiles, FriendlyByteBuf::writeLong);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** S2C. */
	public record Answer(Identifier dimension, int step, long tile, LandTile land) implements CustomPacketPayload {
		public static final Type<Answer> TYPE = new Type<>(ShatteredCitadels.id("survey_answer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = CustomPacketPayload.codec(Answer::write, Answer::new);

		private Answer(FriendlyByteBuf buf) {
			this(buf.readIdentifier(), buf.readVarInt(), buf.readLong(), readLand(buf));
		}

		private static LandTile readLand(FriendlyByteBuf buf) {
			LandTile land = new LandTile(new byte[SIDE * SIDE], new short[SIDE * SIDE], new byte[SIDE * SIDE]);
			buf.readBytes(land.color());

			for (int i = 0; i < SIDE * SIDE; i++) {
				land.height()[i] = buf.readShort();
			}

			buf.readBytes(land.water());
			return land;
		}

		private void write(FriendlyByteBuf buf) {
			buf.writeIdentifier(dimension);
			buf.writeVarInt(step);
			buf.writeLong(tile);
			buf.writeBytes(land.color());

			for (short height : land.height()) {
				buf.writeShort(height);
			}

			buf.writeBytes(land.water());
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private record Key(ResourceKey<Level> dimension, int step, long tile) {
	}

	private static final Map<Key, LandTile> CACHE = new LinkedHashMap<>(256, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, LandTile> eldest) {
			return size() > MAX_CACHED;
		}
	};
	/** Tiles each player still waits for. Server thread only. */
	private static final Map<UUID, Integer> WAITING = new HashMap<>();
	private static @Nullable ExecutorService workers;

	private WorldSurvey() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Answer.TYPE, Answer.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (request, context) -> answer(context.player(), request));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> workers = Executors.newFixedThreadPool(2, task -> {
			Thread thread = new Thread(task, "ShatteredCitadels map");
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			return thread;
		}));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (workers != null) {
				workers.shutdownNow();
				workers = null;
			}

			WAITING.clear();

			synchronized (CACHE) {
				CACHE.clear();
			}
		});
	}

	public static long key(int tileX, int tileZ) {
		return (long) tileX << 32 | tileZ & 0xFFFFFFFFL;
	}

	private static void answer(ServerPlayer player, Request request) {
		int step = request.step;

		if (workers == null || !CitadelConfig.get().map.showWholeWorld || step < 2 || step > MAX_STEP || Integer.bitCount(step) != 1
				|| MapGear.access(player) == MapGear.Access.NONE) {
			return;
		}

		ServerLevel level = player.level();
		MinecraftServer server = level.getServer();
		ResourceKey<Level> dimension = level.dimension();
		UUID id = player.getUUID();

		for (long tile : request.tiles) {
			int x = (int) (tile >> 32);
			int z = (int) tile;
			int span = SIDE * step;

			if (Math.abs((long) x * span) > 30_000_000L || Math.abs((long) z * span) > 30_000_000L || WAITING.getOrDefault(id, 0) >= MAX_WAITING) {
				continue;
			}

			WAITING.merge(id, 1, Integer::sum);
			Key key = new Key(dimension, step, tile);

			try {
				workers.execute(() -> {
					LandTile land = null;

					try {
						land = cached(level, key, x, z);
					} catch (RuntimeException e) {
						ShatteredCitadels.LOGGER.warn("Could not survey {}", key, e);
					}

					LandTile result = land;
					server.execute(() -> {
						WAITING.computeIfPresent(id, (who, count) -> count > 1 ? count - 1 : null);
						ServerPlayer now = server.getPlayerList().getPlayer(id);

						if (result != null && now != null && now.level().dimension() == dimension) {
							ServerPlayNetworking.send(now, new Answer(dimension.identifier(), step, tile, result));
						}
					});
				});
			} catch (RejectedExecutionException e) {
				return; // the world is closing
			}
		}
	}

	private static LandTile cached(ServerLevel level, Key key, int tileX, int tileZ) {
		synchronized (CACHE) {
			LandTile known = CACHE.get(key);

			if (known != null) {
				return known;
			}
		}

		LandTile land = survey(level, key.step, tileX, tileZ);

		synchronized (CACHE) {
			CACHE.put(key, land);
		}

		return land;
	}

	public static LandTile survey(ServerLevel level, int step, int tileX, int tileZ) {
		LandTile land = new LandTile(new byte[SIDE * SIDE], new short[SIDE * SIDE], new byte[SIDE * SIDE]);
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		RandomState random = level.getChunkSource().randomState();
		boolean quick = level.dimension() == Level.OVERWORLD && generator instanceof NoiseBasedChunkGenerator;

		for (int row = 0; row < SIDE; row++) {
			for (int column = 0; column < SIDE; column++) {
				int x = (tileX * SIDE + column) * step + step / 2;
				int z = (tileZ * SIDE + row) * step + step / 2;
				int i = row * SIDE + column;

				if (quick) {
					overworld(generator, random, x, z, land, i);
				} else if (generator instanceof NoiseBasedChunkGenerator noise) {
					noise(level, noise, random, x, z, land, i);
				} else {
					column(level, generator, random, x, z, land, i);
				}
			}
		}

		return land;
	}

	/** The world generator knows how far a point is below the surface. From that follows the height, without building any land. */
	private static void overworld(ChunkGenerator generator, RandomState random, int x, int z, LandTile land, int i) {
		Climate.Sampler sampler = random.sampler();
		int sea = generator.getSeaLevel();
		float below = Climate.unquantizeCoord(sampler.sample(x >> 2, 16, z >> 2).depth());
		int height = Math.clamp(Math.round(67 + below * 128), -60, 300);
		Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(x >> 2, height >> 2, z >> 2, sampler);
		BlockPos top = new BlockPos(x, Math.max(height, sea), z);
		boolean cold = biome.value().coldEnoughToSnow(top, sea);
		int depth = Math.max(0, sea - 1 - height);

		if (depth == 0 && (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) && height <= sea) {
			depth = 1;
		}

		if (depth > 0) {
			land.color()[i] = (byte) (cold ? MapColor.ICE : MapColor.WATER).id;
			land.height()[i] = (short) (sea - 1);
			land.water()[i] = (byte) (cold ? 0 : Math.min(depth, 40));
			return;
		}

		land.color()[i] = (byte) (cold ? MapColor.SNOW : ground(biome, x, z, height)).id;
		land.height()[i] = (short) height;
	}

	private static MapColor ground(Holder<Biome> biome, int x, int z, int height) {
		// Trees do not cover everything: a mix of leaves and grass.
		int dice = Math.floorMod((x * 73428767 ^ z * 912931) >> 5, 100);

		if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BEACH) && !biome.is(Biomes.STONY_SHORE)) {
			return MapColor.SAND;
		} else if (biome.is(BiomeTags.IS_BADLANDS)) {
			return dice < 70 ? MapColor.COLOR_ORANGE : MapColor.TERRACOTTA_ORANGE;
		} else if (biome.is(Biomes.STONY_SHORE) || biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS) || height > 170) {
			return MapColor.STONE;
		} else if (biome.is(Biomes.MUSHROOM_FIELDS)) {
			return MapColor.COLOR_PURPLE;
		} else if (biome.is(Biomes.CHERRY_GROVE)) {
			return dice < 45 ? MapColor.COLOR_PINK : MapColor.GRASS;
		} else if (biome.is(Biomes.PALE_GARDEN)) {
			return dice < 70 ? MapColor.METAL : MapColor.GRASS;
		} else if (biome.is(ConventionalBiomeTags.IS_SWAMP)) {
			return dice < 50 ? MapColor.PLANT : MapColor.COLOR_GREEN;
		} else if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA)) {
			return dice < 72 ? MapColor.PLANT : MapColor.GRASS;
		} else if (biome.is(BiomeTags.IS_SAVANNA)) {
			return dice < 14 ? MapColor.PLANT : dice < 45 ? MapColor.COLOR_LIGHT_GREEN : MapColor.GRASS;
		}

		return dice < 5 ? MapColor.PLANT : MapColor.GRASS;
	}

	/** Nether, End and dimensions of other mods: asks the noise for rock or air every eight blocks, from top to bottom. */
	private static void noise(ServerLevel level, NoiseBasedChunkGenerator generator, RandomState random, int x, int z, LandTile land, int i) {
		DensityFunction density = random.router().finalDensity();
		NoiseGeneratorSettings settings = generator.generatorSettings().value();
		int bottom = generator.getMinY();
		int sea = settings.seaLevel();
		int y = level.dimensionType().hasCeiling() ? bottom + BELOW_ROOF : bottom + generator.getGenDepth() - 8;
		double here = density.compute(new DensityFunction.SinglePointContext(x, y, z));

		while (level.dimensionType().hasCeiling() && here > 0 && y > bottom) {
			y -= CELL;
			here = density.compute(new DensityFunction.SinglePointContext(x, y, z));
		}

		double above = here;

		while (here <= 0 && y > bottom && y > sea - CELL) {
			y -= CELL;
			above = here;
			here = density.compute(new DensityFunction.SinglePointContext(x, y, z));
		}

		// Between rock and air, the surface is where the density passes zero.
		int height = here > 0 && above <= 0 ? y + (int) (CELL * here / Math.max(1.0E-6, here - above)) : y;

		if (height < sea && !settings.defaultFluid().isAir() && settings.defaultFluid().getFluidState().isSource()) {
			boolean lava = settings.defaultFluid().getFluidState().is(FluidTags.LAVA);
			land.color()[i] = (byte) (lava ? MapColor.FIRE : MapColor.WATER).id;
			land.height()[i] = (short) (sea - 1);
			land.water()[i] = (byte) (lava ? 0 : Math.clamp(sea - height, 1, 40));
			return;
		}

		land.height()[i] = (short) height;

		if (here > 0) {
			land.color()[i] = (byte) rock(generator, random, x, height, z).id;
		}
	}

	/** Works for every other kind of world: looks at the blocks of this spot from top to bottom. */
	private static void column(ServerLevel level, ChunkGenerator generator, RandomState random, int x, int z, LandTile land, int i) {
		NoiseColumn blocks = generator.getBaseColumn(x, z, level, random);
		int bottom = level.getMinY();
		int y = level.getMaxY();

		if (level.dimensionType().hasCeiling()) {
			y = Math.min(y, bottom + BELOW_ROOF);

			while (y > bottom && !blocks.getBlock(y).isAir()) {
				y--;
			}
		}

		while (y >= bottom && blocks.getBlock(y).isAir()) {
			y--;
		}

		land.height()[i] = (short) Math.max(y, bottom);

		if (y < bottom) {
			return; // the void
		}

		BlockState top = blocks.getBlock(y);

		if (!top.getFluidState().isEmpty()) {
			boolean lava = top.getFluidState().is(FluidTags.LAVA);
			int depth = 0;

			while (!lava && depth < 40 && y - depth >= bottom && !blocks.getBlock(y - depth).getFluidState().isEmpty()) {
				depth++;
			}

			land.color()[i] = (byte) (lava ? MapColor.FIRE : MapColor.WATER).id;
			land.water()[i] = (byte) depth;
			return;
		}

		land.color()[i] = (byte) rock(generator, random, x, y, z).id;
	}

	private static MapColor rock(ChunkGenerator generator, RandomState random, int x, int y, int z) {
		Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler());

		if (biome.is(Biomes.CRIMSON_FOREST)) {
			return MapColor.CRIMSON_NYLIUM;
		} else if (biome.is(Biomes.WARPED_FOREST)) {
			return MapColor.WARPED_NYLIUM;
		} else if (biome.is(Biomes.SOUL_SAND_VALLEY)) {
			return MapColor.COLOR_BROWN;
		} else if (biome.is(Biomes.BASALT_DELTAS)) {
			return MapColor.COLOR_GRAY;
		} else if (biome.is(BiomeTags.IS_NETHER)) {
			return MapColor.NETHER;
		} else if (biome.is(BiomeTags.IS_END)) {
			return MapColor.SAND;
		} else if (biome.value().coldEnoughToSnow(new BlockPos(x, y, z), generator.getSeaLevel())) {
			return MapColor.SNOW;
		} else {
			return ground(biome, x, z, y);
		}
	}
}
