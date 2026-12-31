package dev.shatteredcitadels.client.map;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.map.LandTile;
import dev.shatteredcitadels.map.WorldSurvey;

/** A square picture of the land around a point: explored land in full detail, everything else as the server worked it out. */
final class MapTexture {
	private static final int SIDE = WorldSurvey.SIDE;
	final Identifier id;
	final int size;
	private final DynamicTexture texture;
	private int drawnX;
	private int drawnZ;
	private int drawnScale;
	private int drawnWidth;
	private int drawnHeight;
	private int drawnRevision = -1;
	private boolean drawnHologram;
	private long drawnAt;

	MapTexture(String name, int size) {
		this.id = ShatteredCitadels.id("dynamic/" + name);
		this.size = size;
		this.texture = new DynamicTexture("ShatteredCitadels " + name, size, size, true);
		Minecraft.getInstance().getTextureManager().register(id, texture);
	}

	/**
	 * @param step blocks per pixel
	 * @param width how much of the picture will be seen, in pixels; the rest is not drawn
	 */
	void draw(int centreX, int centreZ, int step, boolean hologram, int width, int height) {
		width = Math.min(width, size);
		height = Math.min(height, size);
		boolean moved = centreX != drawnX || centreZ != drawnZ || step != drawnScale || hologram != drawnHologram || width != drawnWidth || height != drawnHeight;
		long now = System.currentTimeMillis();

		if (!moved && (drawnRevision == MapScanner.revision && now - drawnAt < 5000 || now - drawnAt < 700)) {
			return;
		}

		drawnX = centreX;
		drawnZ = centreZ;
		drawnScale = step;
		drawnWidth = width;
		drawnHeight = height;
		drawnHologram = hologram;
		drawnRevision = MapScanner.revision;
		drawnAt = now;
		NativeImage image = texture.getPixels();
		Level level = Minecraft.getInstance().level;

		if (image == null || level == null) {
			return;
		}

		// Working out the Nether and the End takes longer, so they come in half the detail.
		int sample = Math.min(WorldSurvey.MAX_STEP, step * (level.dimension() == Level.OVERWORLD ? 2 : 4));
		// Far out, single explored chunks are too small to see.
		boolean showExplored = step < 16;
		int left = (size - width) / 2;
		int top = (size - height) / 2;
		int startX = centreX - size / 2 * step;
		int startZ = centreZ - size / 2 * step;
		// The picture is put together from squares of 16 blocks, or more when one pixel is bigger than that.
		int block = Math.max(1, 16 / step);

		for (int blockY = Math.floorDiv(top, block) * block; blockY < top + height; blockY += block) {
			for (int blockX = Math.floorDiv(left, block) * block; blockX < left + width; blockX += block) {
				int x = startX + blockX * step;
				int z = startZ + blockY * step;
				LandTile explored = showExplored ? MapScanner.tile(x >> 4, z >> 4) : null;
				int found = 0;
				LandTile land = null;

				if (explored == null) {
					int span = sample * SIDE;
					int tileX = Math.floorDiv(x, span);
					int tileZ = Math.floorDiv(z, span);

					for (int coarse = sample; coarse <= Math.min(WorldSurvey.MAX_STEP, sample * 8) && land == null; coarse *= 2) {
						land = SurveyMap.tile(coarse, Math.floorDiv(x, coarse * SIDE), Math.floorDiv(z, coarse * SIDE));
						found = coarse;
					}

					if (land == null || found != sample) {
						SurveyMap.want(sample, tileX, tileZ, Math.hypot((tileX + 0.5) * span - centreX, (tileZ + 0.5) * span - centreZ));
					}

					if (land == null) {
						explored = MapScanner.tile(x >> 4, z >> 4);
					}
				}

				for (int py = Math.max(blockY, 0); py < Math.min(blockY + block, size); py++) {
					for (int px = Math.max(blockX, 0); px < Math.min(blockX + block, size); px++) {
						int wx = startX + px * step;
						int wz = startZ + py * step;
						image.setPixel(px, py, explored != null ? explored(explored, wx, wz, step, hologram)
								: land != null ? surveyed(land, wx, wz, found, hologram) : unknown(wx, wz, step, hologram));
					}
				}
			}
		}

		texture.upload();
	}

	private static int unknown(int x, int z, int step, boolean hologram) {
		boolean line = Math.floorMod(x, 64 * step) < step || Math.floorMod(z, 64 * step) < step;
		return hologram ? line ? 0xFF124452 : 0xFF061820 : line ? 0xFF262A30 : 0xFF14171B;
	}

	private static int explored(LandTile tile, int x, int z, int step, boolean hologram) {
		int i = (z & 15) * 16 + (x & 15);
		int height = tile.height()[i];
		int west = (x & 15) >= step ? tile.height()[i - step] : MapScanner.heightAt(x - step, z);
		int north = (z & 15) >= step ? tile.height()[i - 16 * step] : MapScanner.heightAt(x, z - step);
		west = west == Integer.MIN_VALUE ? height : west;
		north = north == Integer.MIN_VALUE ? height : north;
		return color(tile, i, height, west, north, 0.11F, 8, 1, hologram);
	}

	private static int surveyed(LandTile tile, int x, int z, int step, boolean hologram) {
		int column = Math.floorMod(Math.floorDiv(x, step), SIDE);
		int row = Math.floorMod(Math.floorDiv(z, step), SIDE);
		int i = row * SIDE + column;
		int height = tile.height()[i];
		// At the edge of a tile the slope of the neighbour inside will do.
		int west = column > 0 ? tile.height()[i - 1] : 2 * height - tile.height()[i + 1];
		int north = row > 0 ? tile.height()[i - SIDE] : 2 * height - tile.height()[i + SIDE];
		return color(tile, i, height, west, north, 0.13F / (float) Math.pow(step, 0.6), step <= 8 ? 8 : step <= 32 ? 16 : 0, 0.92F, hologram);
	}

	private static int color(LandTile tile, int i, int height, int west, int north, float relief, int contours, float dim, boolean hologram) {
		if (tile.color()[i] == 0) {
			return hologram ? 0xFF040B12 : 0xFF0B0713; // the void
		}

		if ((tile.color()[i] & 0xFF) == MapColor.FIRE.id) {
			return hologram ? 0xFFE8641E : 0xFFF07818; // lava
		}

		int depth = tile.water()[i];
		// Light from the north-west, like on a printed relief map.
		float light = depth > 0 ? 1.05F - Math.min(depth, 40) * 0.0165F : Math.clamp(0.9F + ((height - west) + (height - north)) * relief, 0.5F, 1.4F);
		light *= dim;
		int base = MapColor.byId(tile.color()[i] & 0xFF).col;
		float r = (base >> 16 & 0xFF) * light;
		float g = (base >> 8 & 0xFF) * light;
		float b = (base & 0xFF) * light;

		if (hologram) {
			float grey = (r * 0.3F + g * 0.59F + b * 0.11F) / 255;
			boolean contour = contours > 0 && depth == 0 && (Math.floorDiv(height, contours) != Math.floorDiv(west, contours) || Math.floorDiv(height, contours) != Math.floorDiv(north, contours));
			float glow = contour ? dim * dim : 0;
			r = r * 0.34F + 18 * grey + 70 * glow;
			g = g * 0.42F + 118 * grey + 95 * glow;
			b = b * 0.42F + 150 * grey + 100 * glow;

			if (depth > 0) {
				b += 38;
			}
		} else {
			float grey = r * 0.3F + g * 0.59F + b * 0.11F;
			r = grey + (r - grey) * 1.25F;
			g = grey + (g - grey) * 1.25F;
			b = grey + (b - grey) * 1.25F;
		}

		return 0xFF000000 | channel(r) << 16 | channel(g) << 8 | channel(b);
	}

	private static int channel(float value) {
		return Math.clamp((int) value, 0, 255);
	}
}
