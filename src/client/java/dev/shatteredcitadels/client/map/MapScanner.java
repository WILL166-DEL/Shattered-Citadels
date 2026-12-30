package dev.shatteredcitadels.client.map;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.jspecify.annotations.Nullable;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.client.ClientConfig;

/** Reads the land around the player, a few chunks per tick, and remembers it. */
public final class MapScanner {
	/** 16 x 16 surface: map colour id, height, and depth of water. */
	record Tile(byte[] color, short[] height, byte[] water) {
	}

	private static final int CHUNKS_PER_TICK = 6;
	private static final int MAX_TILES = 40_000;
	private static final int VERSION = 1;

	private static Map<Long, Tile> tiles = new HashMap<>();
	private static @Nullable String world;
	private static int spiral;
	/** Goes up whenever something changed, so textures know when to redraw. */
	static int revision;

	private MapScanner() {
	}

	public static void tick(Minecraft client) {
		ClientLevel level = client.level;

		if (level == null || client.player == null) {
			return;
		}

		String here = worldName(client, level);

		if (!here.equals(world)) {
			save();
			world = here;
			tiles = load(here);
			spiral = 0;
			revision++;
		}

		int radius = Math.min(16, client.options.getEffectiveRenderDistance());
		int side = 2 * radius + 1;
		int px = client.player.getBlockX() >> 4;
		int pz = client.player.getBlockZ() >> 4;

		for (int i = 0; i < CHUNKS_PER_TICK; i++) {
			int[] offset = spiral(spiral);
			spiral = (spiral + 1) % (side * side);
			int x = px + offset[0];
			int z = pz + offset[1];

			if (level.hasChunk(x, z) && level.getChunk(x, z) instanceof LevelChunk chunk && !chunk.isEmpty()) {
				if (tiles.size() < MAX_TILES || tiles.containsKey(key(x, z))) {
					tiles.put(key(x, z), scan(level, chunk, client.player.getBlockY()));
					revision++;
				}
			}
		}
	}

	/** Square spiral, so the land next to the player comes first. */
	private static int[] spiral(int n) {
		if (n == 0) {
			return new int[] {0, 0};
		}

		int ring = (int) Math.ceil((Math.sqrt(n + 1) - 1) / 2);
		int length = 2 * ring;
		int last = (2 * ring + 1) * (2 * ring + 1) - 1;
		int back = last - n;
		int step = back % length;
		return switch (back / length) {
			case 0 -> new int[] {ring - step, ring};
			case 1 -> new int[] {-ring, ring - step};
			case 2 -> new int[] {-ring + step, -ring};
			default -> new int[] {ring, -ring + step};
		};
	}

	private static Tile scan(ClientLevel level, LevelChunk chunk, int playerY) {
		byte[] color = new byte[256];
		short[] height = new short[256];
		byte[] water = new byte[256];
		boolean roofed = level.dimensionType().hasCeiling();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();

		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int y = roofed ? Math.min(playerY + 12, level.getMaxY()) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				pos.set(minX + x, y, minZ + z);

				// Under a roof: down through the ceiling into the open, then on to the floor.
				if (roofed) {
					while (pos.getY() > level.getMinY() && !chunk.getBlockState(pos).isAir()) {
						pos.move(0, -1, 0);
					}
				}

				BlockState state = chunk.getBlockState(pos);
				MapColor mapColor = state.getMapColor(level, pos);

				while (mapColor == MapColor.NONE && pos.getY() > level.getMinY()) {
					pos.move(0, -1, 0);
					state = chunk.getBlockState(pos);
					mapColor = state.getMapColor(level, pos);
				}

				int i = z * 16 + x;
				color[i] = (byte) mapColor.id;
				height[i] = (short) pos.getY();
				int depth = 0;

				while (!state.getFluidState().isEmpty() && depth < 40 && pos.getY() > level.getMinY()) {
					depth++;
					pos.move(0, -1, 0);
					state = chunk.getBlockState(pos);
				}

				water[i] = (byte) depth;
			}
		}

		return new Tile(color, height, water);
	}

	static long key(int chunkX, int chunkZ) {
		return ChunkPos.pack(chunkX, chunkZ);
	}

	static @Nullable Tile tile(int chunkX, int chunkZ) {
		return tiles.get(key(chunkX, chunkZ));
	}

	/** Height of explored land, or {@link Integer#MIN_VALUE}. */
	public static int heightAt(int x, int z) {
		Tile tile = tile(x >> 4, z >> 4);
		return tile == null ? Integer.MIN_VALUE : tile.height[(z & 15) * 16 + (x & 15)];
	}

	public static int size() {
		return tiles.size();
	}

	// ---------------------------------------------------------------- memory between sessions

	private static String worldName(Minecraft client, ClientLevel level) {
		String place = client.getSingleplayerServer() != null ? "local_" + client.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
				.toAbsolutePath().normalize().getFileName() : client.getCurrentServer() != null ? "server_" + client.getCurrentServer().ip : "unknown";
		return (place + "/" + level.dimension().identifier()).replaceAll("[^A-Za-z0-9_./-]", "_").replace("..", "_");
	}

	private static Path file(String name) {
		return FabricLoader.getInstance().getGameDir().resolve("shatteredcitadels_map").resolve(name + ".map");
	}

	private static Map<Long, Tile> load(String name) {
		Map<Long, Tile> loaded = new HashMap<>();

		if (!ClientConfig.get().saveExploredMap || !Files.exists(file(name))) {
			return loaded;
		}

		try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file(name))))) {
			if (in.readInt() != VERSION) {
				return loaded;
			}

			int count = Math.min(in.readInt(), MAX_TILES);

			for (int n = 0; n < count; n++) {
				long key = in.readLong();
				Tile tile = new Tile(in.readNBytes(256), new short[256], new byte[256]);

				for (int i = 0; i < 256; i++) {
					tile.height[i] = in.readShort();
				}

				in.readFully(tile.water);
				loaded.put(key, tile);
			}
		} catch (IOException e) {
			ShatteredCitadels.LOGGER.warn("Could not read the explored map {}", name, e);
		}

		return loaded;
	}

	public static void save() {
		if (world == null || tiles.isEmpty() || !ClientConfig.get().saveExploredMap) {
			return;
		}

		try {
			Files.createDirectories(file(world).getParent());

			try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file(world))))) {
				out.writeInt(VERSION);
				out.writeInt(tiles.size());

				for (Map.Entry<Long, Tile> entry : tiles.entrySet()) {
					out.writeLong(entry.getKey());
					out.write(entry.getValue().color);

					for (short height : entry.getValue().height) {
						out.writeShort(height);
					}

					out.write(entry.getValue().water);
				}
			}
		} catch (IOException e) {
			ShatteredCitadels.LOGGER.warn("Could not save the explored map", e);
		}
	}

	public static void leave() {
		save();
		world = null;
		tiles = new HashMap<>();
		revision++;
	}
}
