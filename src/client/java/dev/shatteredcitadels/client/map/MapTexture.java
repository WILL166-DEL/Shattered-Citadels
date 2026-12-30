package dev.shatteredcitadels.client.map;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;

import dev.shatteredcitadels.ShatteredCitadels;

/** A square picture of the explored land around a point. */
final class MapTexture {
	final Identifier id;
	final int size;
	private final DynamicTexture texture;
	private int drawnX;
	private int drawnZ;
	private int drawnScale;
	private int drawnRevision = -1;
	private boolean drawnHologram;
	private long drawnAt;

	MapTexture(String name, int size) {
		this.id = ShatteredCitadels.id("dynamic/" + name);
		this.size = size;
		this.texture = new DynamicTexture("ShatteredCitadels " + name, size, size, true);
		Minecraft.getInstance().getTextureManager().register(id, texture);
	}

	/** @param step blocks per pixel */
	void draw(int centreX, int centreZ, int step, boolean hologram) {
		boolean moved = centreX != drawnX || centreZ != drawnZ || step != drawnScale || hologram != drawnHologram;
		long now = System.currentTimeMillis();

		if (!moved && (drawnRevision == MapScanner.revision || now - drawnAt < 700)) {
			return;
		}

		drawnX = centreX;
		drawnZ = centreZ;
		drawnScale = step;
		drawnHologram = hologram;
		drawnRevision = MapScanner.revision;
		drawnAt = now;
		NativeImage image = texture.getPixels();

		if (image == null) {
			return;
		}

		int startX = centreX - size / 2 * step;
		int startZ = centreZ - size / 2 * step;
		MapScanner.Tile tile = null;
		int tileX = Integer.MIN_VALUE;
		int tileZ = Integer.MIN_VALUE;

		for (int py = 0; py < size; py++) {
			int z = startZ + py * step;

			for (int px = 0; px < size; px++) {
				int x = startX + px * step;

				if (x >> 4 != tileX || z >> 4 != tileZ) {
					tileX = x >> 4;
					tileZ = z >> 4;
					tile = MapScanner.tile(tileX, tileZ);
				}

				image.setPixel(px, py, tile == null ? unknown(x, z, hologram) : color(tile, x, z, step, hologram));
			}
		}

		texture.upload();
	}

	private static int unknown(int x, int z, boolean hologram) {
		boolean line = (x & 63) == 0 || (z & 63) == 0;
		return hologram ? line ? 0xB0124452 : 0xB0061820 : line ? 0xC0262A30 : 0xC014171B;
	}

	private static int color(MapScanner.Tile tile, int x, int z, int step, boolean hologram) {
		int i = (z & 15) * 16 + (x & 15);
		int height = tile.height()[i];
		int west = (x & 15) >= step ? tile.height()[i - step] : MapScanner.heightAt(x - step, z);
		int north = (z & 15) >= step ? tile.height()[i - 16 * step] : MapScanner.heightAt(x, z - step);
		west = west == Integer.MIN_VALUE ? height : west;
		north = north == Integer.MIN_VALUE ? height : north;
		int depth = tile.water()[i];
		// Light from the north-west, like on a printed relief map.
		float light = depth > 0 ? 1.05F - Math.min(depth, 24) * 0.022F : Math.clamp(0.9F + ((height - west) + (height - north)) * 0.11F, 0.45F, 1.4F);
		int base = MapColor.byId(tile.color()[i] & 0xFF).col;
		float r = (base >> 16 & 0xFF) * light;
		float g = (base >> 8 & 0xFF) * light;
		float b = (base & 0xFF) * light;

		if (hologram) {
			float grey = (r * 0.3F + g * 0.59F + b * 0.11F) / 255;
			boolean contour = depth == 0 && (Math.floorDiv(height, 8) != Math.floorDiv(west, 8) || Math.floorDiv(height, 8) != Math.floorDiv(north, 8));
			float glow = contour ? 1.0F : 0;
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

		return 0xF0000000 | channel(r) << 16 | channel(g) << 8 | channel(b);
	}

	private static int channel(float value) {
		return Math.clamp((int) value, 0, 255);
	}
}
