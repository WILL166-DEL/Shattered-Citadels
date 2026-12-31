package dev.shatteredcitadels.client.map;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.client.ClientConfig;
import dev.shatteredcitadels.map.MapGear;

/** The small map in the corner of the screen: with the map in hand, on the wrist, or built into a mech. */
public final class Minimap {
	private static final int TEXTURE = 256;
	private static @Nullable MapTexture texture;

	private Minimap() {
	}

	public static void init() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ShatteredCitadels.id("minimap"), Minimap::draw);
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null || client.level == null || client.screen instanceof MapScreen || MapGear.access(player) != MapGear.Access.ACTIVE) {
			return;
		}

		if (texture == null) {
			texture = new MapTexture("minimap", TEXTURE);
		}

		ClientConfig config = ClientConfig.get();
		int size = Math.min(config.minimapSize, graphics.guiHeight() / 3);
		String corner = config.minimapCorner;
		int left = corner.endsWith("right") ? graphics.guiWidth() - size - 8 : 8;
		int top = corner.startsWith("bottom") ? graphics.guiHeight() - size - 44 : 8;
		float partialTick = delta.getGameTimeDeltaPartialTick(false);
		double px = player.getPosition(partialTick).x;
		double pz = player.getPosition(partialTick).z;
		int blockX = Mth.floor(px);
		int blockZ = Mth.floor(pz);
		// Redrawing for every step would be wasteful: the picture only moves on after 16 blocks.
		int centreX = Math.floorDiv(blockX, 16) * 16 + 8;
		int centreZ = Math.floorDiv(blockZ, 16) * 16 + 8;
		texture.draw(centreX, centreZ, 1, config.hologram, size + 20, size + 20);

		graphics.fill(left - 2, top - 2, left + size + 2, top + size + 2, 0xC0061218);
		float u = (float) (px - centreX + TEXTURE / 2.0 - size / 2.0);
		float v = (float) (pz - centreZ + TEXTURE / 2.0 - size / 2.0);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture.id, left, top, u, v, size, size, TEXTURE, TEXTURE);

		if (config.hologram) {
			int scan = (int) (System.currentTimeMillis() / 28 % (size + 30));
			graphics.fillGradient(left, top + Math.max(0, scan - 14), left + size, top + Math.min(size, scan), 0x0040F0FF, 0x3840F0FF);
		}

		int middle = size / 2;

		for (MapIcons.Icon icon : MapIcons.collect(client, partialTick)) {
			double dx = icon.x() - px;
			double dz = icon.z() - pz;
			double far = Math.max(Math.abs(dx), Math.abs(dz)) / (middle - 5);

			if (far > 1) {
				if (!icon.keepOnEdge()) {
					continue;
				}

				dx /= far;
				dz /= far;
			}

			MapIcons.draw(graphics, far > 1 && icon.shape() == MapIcons.Shape.BIG_DIAMOND ? MapIcons.Shape.DIAMOND : icon.shape(),
					left + middle + (int) Math.round(dx), top + middle + (int) Math.round(dz), icon.color());
		}

		MapIcons.player(graphics, left + middle, top + middle, player.getViewYRot(partialTick));
		frame(graphics, left - 2, top - 2, left + size + 2, top + size + 2);
		Font font = client.font;
		graphics.centeredText(font, "N", left + middle, top + 1, MapIcons.CYAN);
		String place = String.format(Locale.ROOT, "%d  %d  %d", blockX, player.getBlockY(), blockZ);
		graphics.centeredText(font, place, left + middle, top + size + 5, MapIcons.CYAN);

		graphics.centeredText(font, MapIcons.dimension(client.level), left + middle, top + size + 15, MapIcons.CYAN);
		BlockPos waypoint = MapIcons.waypoint();

		if (waypoint != null) {
			int distance = (int) Math.hypot(waypoint.getX() - px, waypoint.getZ() - pz);
			graphics.centeredText(font, Component.translatable("hud.shatteredcitadels.waypoint", distance), left + middle, top + size + 25, MapIcons.WHITE);
		}
	}

	/** Thin edge with bright corner brackets. */
	static void frame(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
		int dim = 0xFF1E6E7E;
		graphics.fill(left, top, right, top + 1, dim);
		graphics.fill(left, bottom - 1, right, bottom, dim);
		graphics.fill(left, top, left + 1, bottom, dim);
		graphics.fill(right - 1, top, right, bottom, dim);
		int length = 10;

		for (int side = 0; side < 4; side++) {
			boolean east = side % 2 == 1;
			boolean south = side >= 2;
			int x = east ? right - length : left;
			int y = south ? bottom - 2 : top;
			graphics.fill(x, y, x + length, y + 2, MapIcons.CYAN);
			x = east ? right - 2 : left;
			y = south ? bottom - length : top;
			graphics.fill(x, y, x + 2, y + length, MapIcons.CYAN);
		}
	}
}
