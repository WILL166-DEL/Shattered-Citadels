package dev.shatteredcitadels.client.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import dev.shatteredcitadels.client.ClientConfig;
import dev.shatteredcitadels.client.ShatteredCitadelsClient;
import dev.shatteredcitadels.map.MapGear;
import dev.shatteredcitadels.map.MapMarkers;

/** The big map. Drag to move, wheel to zoom, left click sets the waypoint, right click removes it. */
public final class MapScreen extends Screen {
	private static final int TEXTURE = 1024;
	/** Screen pixels per block. */
	private static final float[] ZOOMS = {1 / 32F, 1 / 16F, 1 / 8F, 0.25F, 0.5F, 1, 2, 4};
	private static final int START = 3;
	private static final double LIMIT = 29_900_000;
	private static @Nullable MapTexture texture;
	/** Stays as it was when the map is opened again. */
	private static int lastZoom = START;

	private double centreX;
	private double centreZ;
	private int zoom = lastZoom;
	private boolean follow = true;
	private double dragged;
	private int left;
	private int top;
	private int right;
	private int bottom;

	public MapScreen() {
		super(Component.translatable("screen.shatteredcitadels.map"));
	}

	@Override
	protected void init() {
		left = 12;
		top = 24;
		right = width - 12;
		bottom = height - 34;
		int y = height - 26;
		List<Button> buttons = new ArrayList<>();
		buttons.add(Button.builder(Component.translatable("screen.shatteredcitadels.map.centre"), button -> follow = true).bounds(0, y, 90, 20).build());
		buttons.add(Button.builder(Component.literal("-"), button -> zoom(-1)).bounds(0, y, 20, 20).build());
		buttons.add(Button.builder(Component.literal("+"), button -> zoom(1)).bounds(0, y, 20, 20).build());
		buttons.add(Button.builder(Component.translatable("screen.shatteredcitadels.map.style"), button -> {
			ClientConfig.get().hologram = !ClientConfig.get().hologram;
			ClientConfig.save();
		}).bounds(0, y, 110, 20).build());

		if (!MapGear.wrist(minecraft.player).isEmpty()) {
			buttons.add(Button.builder(Component.translatable("screen.shatteredcitadels.map.unequip"), button -> {
				ClientPlayNetworking.send(new MapMarkers.UnequipPayload());
				onClose();
			}).bounds(0, y, 110, 20).build());
		}

		int total = buttons.stream().mapToInt(button -> button.getWidth() + 4).sum() - 4;
		int x = (width - total) / 2;

		for (Button button : buttons) {
			button.setX(x);
			x += button.getWidth() + 4;
			addRenderableWidget(button);
		}
	}

	private void zoom(int step) {
		zoom = Mth.clamp(zoom + step, 0, ZOOMS.length - 1);
		lastZoom = zoom;
	}

	private float scale() {
		return ZOOMS[zoom];
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		extractTransparentBackground(graphics);

		if (minecraft.player == null || minecraft.level == null) {
			return;
		}

		if (follow) {
			centreX = minecraft.player.getX();
			centreZ = minecraft.player.getZ();
		}

		if (texture == null) {
			texture = new MapTexture("map", TEXTURE);
		}

		// Far out, one pixel stands for several blocks, so the picture always covers the whole screen.
		int step = scale() >= 1 ? 1 : (int) (1 / scale());
		float pixel = scale() * step;
		int grid = 32 * step;
		int textureX = Math.floorDiv((int) Math.floor(centreX), grid) * grid + grid / 2;
		int textureZ = Math.floorDiv((int) Math.floor(centreZ), grid) * grid + grid / 2;
		// The seen part, and a margin for the grid that the picture snaps to.
		texture.draw(textureX, textureZ, step, ClientConfig.get().hologram, (int) ((right - left) / pixel) + 72, (int) ((bottom - top) / pixel) + 72);
		graphics.fill(left, top, right, bottom, ClientConfig.get().hologram ? 0xF0061218 : 0xF0101215);
		graphics.enableScissor(left, top, right, bottom);
		float x = (left + right) / 2F + (float) (textureX - centreX) * scale() - TEXTURE / 2F * pixel;
		float y = (top + bottom) / 2F + (float) (textureZ - centreZ) * scale() - TEXTURE / 2F * pixel;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(pixel, pixel);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture.id, 0, 0, 0, 0, TEXTURE, TEXTURE, TEXTURE, TEXTURE);
		graphics.pose().popMatrix();

		if (ClientConfig.get().hologram) {
			hologram(graphics);
		}

		icons(graphics, mouseX, mouseY, partialTick);
		graphics.disableScissor();
		Minimap.frame(graphics, left - 1, top - 1, right + 1, bottom + 1);
		graphics.text(font, Component.empty().append(title).append(" - ").append(MapIcons.dimension(minecraft.level)), left, 9, MapIcons.CYAN);
		boolean inside = mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
		int blockX = inside ? blockX(mouseX) : minecraft.player.getBlockX();
		int blockZ = inside ? blockZ(mouseY) : minecraft.player.getBlockZ();
		String place = String.format(Locale.ROOT, "X %d   Z %d", blockX, blockZ);
		graphics.text(font, place, right - font.width(place), 9, MapIcons.WHITE);
	}

	private void hologram(GuiGraphicsExtractor graphics) {
		for (int line = top; line < bottom; line += 3) {
			graphics.fill(left, line, right, line + 1, 0x14000000);
		}

		int size = bottom - top;
		int scan = (int) (System.currentTimeMillis() / 14 % (size + 80));
		graphics.fillGradient(left, top + Math.max(0, scan - 40), right, top + Math.min(size, scan), 0x0040F0FF, 0x2440F0FF);
	}

	private void icons(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Component hovered = null;

		for (MapIcons.Icon icon : MapIcons.collect(minecraft, partialTick)) {
			int x = screenX(icon.x());
			int y = screenY(icon.z());
			boolean outside = x < left + 6 || x > right - 7 || y < top + 6 || y > bottom - 7;

			if (outside && !icon.keepOnEdge()) {
				continue;
			}

			x = Mth.clamp(x, left + 6, right - 7);
			y = Mth.clamp(y, top + 6, bottom - 7);
			boolean important = icon.keepOnEdge();
			MapIcons.draw(graphics, !important && scale() < 0.1F ? MapIcons.Shape.DOT : icon.shape(), x, y, icon.color());

			if (icon.label() != null && !outside && scale() >= (important ? 0.1F : 0.25F)) {
				graphics.centeredText(font, icon.label(), x, y + 8, icon.color());
			}

			if (icon.label() != null && Math.abs(mouseX - x) < 7 && Math.abs(mouseY - y) < 7) {
				int distance = (int) Math.hypot(icon.x() - minecraft.player.getX(), icon.z() - minecraft.player.getZ());
				hovered = Component.translatable("screen.shatteredcitadels.map.distance", icon.label(), distance);
			}
		}

		MapIcons.player(graphics, screenX(minecraft.player.getX()), screenY(minecraft.player.getZ()), minecraft.player.getViewYRot(partialTick));

		if (hovered != null) {
			graphics.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
		}
	}

	private int screenX(double x) {
		return (int) Math.round((left + right) / 2.0 + (x - centreX) * scale());
	}

	private int screenY(double z) {
		return (int) Math.round((top + bottom) / 2.0 + (z - centreZ) * scale());
	}

	private int blockX(double mouseX) {
		return Mth.floor(centreX + (mouseX - (left + right) / 2.0) / scale());
	}

	private int blockZ(double mouseY) {
		return Mth.floor(centreZ + (mouseY - (top + bottom) / 2.0) / scale());
	}

	// ---------------------------------------------------------------- input

	private boolean onMap(double x, double y) {
		return x >= left && x < right && y >= top && y < bottom;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		dragged = 0;

		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (event.button() == 1 && onMap(event.x(), event.y())) {
			MapIcons.setWaypoint(null);
			return true;
		}

		return onMap(event.x(), event.y());
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event.button() == 0 && onMap(event.x(), event.y())) {
			dragged += Math.abs(dx) + Math.abs(dy);

			if (dragged > 3) {
				follow = false;
				centreX = Mth.clamp(centreX - dx / scale(), -LIMIT, LIMIT);
				centreZ = Mth.clamp(centreZ - dy / scale(), -LIMIT, LIMIT);
			}

			return true;
		}

		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() == 0 && dragged <= 3 && onMap(event.x(), event.y())) {
			int x = blockX(event.x());
			int z = blockZ(event.y());
			MapIcons.setWaypoint(new BlockPos(x, Math.max(0, MapScanner.heightAt(x, z)), z));
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		zoom(scrollY > 0 ? 1 : -1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (ShatteredCitadelsClient.MAP_KEY.matches(event)) {
			onClose();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
