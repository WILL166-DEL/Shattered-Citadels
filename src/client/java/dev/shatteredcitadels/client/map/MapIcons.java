package dev.shatteredcitadels.client.map;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enemy;

import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.map.MapGear;
import dev.shatteredcitadels.map.MapMarkers;

/** Everything drawn on top of the land. */
public final class MapIcons {
	static final int CYAN = 0xFF7FF4FF;
	static final int GOLD = 0xFFFFC94D;
	static final int GREEN = 0xFF66E08A;
	static final int PURPLE = 0xFFD77BFF;
	static final int RED = 0xFFFF4B4B;
	static final int WHITE = 0xFFF2FBFF;
	static final int DARK = 0xE0081016;

	/** From the server. */
	public static List<MapMarkers.Marker> markers = List.of();
	/** Set by clicking on the big map. */
	static @Nullable BlockPos waypoint;

	record Icon(double x, double z, int color, Shape shape, @Nullable Component label, boolean keepOnEdge) {
	}

	enum Shape {
		DOT, DIAMOND, BIG_DIAMOND, SQUARE, CROSS
	}

	/** On leaving a world. */
	public static void reset() {
		markers = List.of();
		waypoint = null;
	}

	private MapIcons() {
	}

	static List<Icon> collect(Minecraft client, float partialTick) {
		List<Icon> icons = new ArrayList<>();

		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity == client.player || entity.isInvisible()) {
				continue;
			}

			double x = entity.getPosition(partialTick).x;
			double z = entity.getPosition(partialTick).z;

			if (entity instanceof CitadelBoss || entity instanceof EnderDragon) {
				icons.add(new Icon(x, z, RED, Shape.CROSS, entity.getDisplayName(), true));
			} else if (MapGear.isVehicle(entity)) {
				icons.add(new Icon(x, z, GOLD, Shape.SQUARE, entity.getDisplayName(), false));
			} else if (entity instanceof Enemy) {
				icons.add(new Icon(x, z, RED, Shape.DOT, null, false));
			}
		}

		for (MapMarkers.Marker marker : markers) {
			Component label = MapMarkers.label(marker);

			switch (marker.type()) {
				case CITADEL -> icons.add(new Icon(marker.x(), marker.z(), GOLD, Shape.BIG_DIAMOND, label, true));
				case CITADEL_CLEARED -> icons.add(new Icon(marker.x(), marker.z(), GREEN, Shape.DIAMOND, label, false));
				case PORTAL -> icons.add(new Icon(marker.x(), marker.z(), PURPLE, Shape.BIG_DIAMOND, label, true));
				case PLAYER -> icons.add(new Icon(marker.x(), marker.z(), WHITE, Shape.SQUARE, label, false));
			}
		}

		if (waypoint != null) {
			icons.add(new Icon(waypoint.getX(), waypoint.getZ(), CYAN, Shape.CROSS, Component.translatable("marker.shatteredcitadels.waypoint"), true));
		}

		return icons;
	}

	static void draw(GuiGraphicsExtractor graphics, Shape shape, int x, int y, int color) {
		switch (shape) {
			case DOT -> {
				graphics.fill(x - 1, y - 1, x + 2, y + 2, DARK);
				graphics.fill(x, y, x + 1, y + 1, color);
				graphics.fill(x - 1, y, x + 2, y + 1, color);
				graphics.fill(x, y - 1, x + 1, y + 2, color);
			}
			case SQUARE -> {
				graphics.fill(x - 3, y - 3, x + 4, y + 4, DARK);
				graphics.fill(x - 2, y - 2, x + 3, y + 3, color);
			}
			case DIAMOND -> diamond(graphics, x, y, 3, color);
			case BIG_DIAMOND -> diamond(graphics, x, y, 5, color);
			case CROSS -> {
				for (int i = -3; i <= 3; i++) {
					graphics.fill(x + i - 1, y + i, x + i + 2, y + i + 1, DARK);
					graphics.fill(x + i - 1, y - i, x + i + 2, y - i + 1, DARK);
				}

				for (int i = -3; i <= 3; i++) {
					graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
					graphics.fill(x + i, y - i, x + i + 1, y - i + 1, color);
				}
			}
		}
	}

	private static void diamond(GuiGraphicsExtractor graphics, int x, int y, int radius, int color) {
		for (int i = -radius; i <= radius; i++) {
			int half = radius - Math.abs(i);
			graphics.fill(x - half - 1, y + i, x + half + 2, y + i + 1, DARK);
		}

		for (int i = -radius + 1; i < radius; i++) {
			int half = radius - 1 - Math.abs(i);
			graphics.fill(x - half, y + i, x + half + 1, y + i + 1, color);
		}

		if (radius > 3) {
			graphics.fill(x, y - 1, x + 1, y + 2, DARK);
			graphics.fill(x - 1, y, x + 2, y + 1, DARK);
		}
	}

	/** An arrow head that points where the player looks. */
	static void player(GuiGraphicsExtractor graphics, float x, float y, float yaw) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().rotate((float) Math.toRadians(yaw + 180));

		for (int row = 0; row < 8; row++) {
			int half = row / 2 + 1;
			graphics.fill(-half - 1, row - 5, half + 1, row - 4, DARK);
		}

		for (int row = 0; row < 7; row++) {
			int half = row / 2;
			graphics.fill(-half - (row > 0 ? 0 : 0), row - 4, half + 1, row - 3, row > 4 && half > 1 ? CYAN : WHITE);
		}

		graphics.pose().popMatrix();
	}
}
