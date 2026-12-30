package dev.shatteredcitadels.client;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

import dev.shatteredcitadels.ShatteredCitadels;

/** {@code config/shatteredcitadels-client.json}: how things look for this player only. */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ClientConfig current = new ClientConfig();

	/** The built-in colours, glow and shading. Key K. Rests while an Iris shader pack is on. */
	public boolean realisticLook = true;
	public boolean screenShake = true;
	/** top_left, top_right, bottom_left or bottom_right. */
	public String minimapCorner = "top_left";
	public int minimapSize = 88;
	/** True = blue hologram, false = natural colours. */
	public boolean hologram = true;
	/** Remember explored land between sessions. */
	public boolean saveExploredMap = true;

	public static ClientConfig get() {
		return current;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(ShatteredCitadels.MOD_ID + "-client.json");
	}

	static void load() {
		if (Files.exists(path())) {
			try (Reader reader = Files.newBufferedReader(path())) {
				ClientConfig loaded = GSON.fromJson(reader, ClientConfig.class);
				current = loaded == null ? current : loaded;
				current.minimapCorner = current.minimapCorner == null ? "top_left" : current.minimapCorner;
				current.minimapSize = Math.clamp(current.minimapSize, 48, 200);
			} catch (IOException | JsonParseException e) {
				ShatteredCitadels.LOGGER.warn("Could not read {}, using the defaults", path(), e);
				return;
			}
		}

		save();
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(current));
		} catch (IOException e) {
			ShatteredCitadels.LOGGER.warn("Could not write {}", path(), e);
		}
	}
}
