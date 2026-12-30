package dev.shatteredcitadels.client.look;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Copies the bundled shader pack into the shaderpacks folder before Iris starts. The first time, it is also selected, unless
 * the player already uses another pack. After that, whatever the player chooses stays.
 */
public final class ShaderPackInstaller implements PreLaunchEntrypoint {
	/** Not the one from the main class: nothing of the game may be loaded this early. */
	private static final Logger LOGGER = LoggerFactory.getLogger("ShatteredCitadels");
	private static final String PACK = "ShatteredRealism.zip";

	@Override
	public void onPreLaunch() {
		FabricLoader loader = FabricLoader.getInstance();

		if (loader.getEnvironmentType() != EnvType.CLIENT || !loader.isModLoaded("iris")) {
			return;
		}

		Path target = loader.getGameDir().resolve("shaderpacks").resolve(PACK);

		try (InputStream pack = ShaderPackInstaller.class.getResourceAsStream("/" + PACK)) {
			if (pack == null) {
				return;
			}

			boolean first = !Files.exists(target);
			Files.createDirectories(target.getParent());
			Files.copy(pack, target, StandardCopyOption.REPLACE_EXISTING);

			if (first) {
				select(loader.getConfigDir().resolve("iris.properties"));
			}
		} catch (IOException e) {
			LOGGER.warn("Could not install the shader pack", e);
		}
	}

	private static void select(Path file) throws IOException {
		Properties properties = new Properties();

		if (Files.exists(file)) {
			try (InputStream in = Files.newInputStream(file)) {
				properties.load(in);
			}
		}

		if (!properties.getProperty("shaderPack", "").isBlank()) {
			return;
		}

		properties.setProperty("shaderPack", PACK);
		properties.setProperty("enableShaders", "true");
		Files.createDirectories(file.getParent());

		try (OutputStream out = Files.newOutputStream(file)) {
			properties.store(out, null);
		}

		LOGGER.info("Selected the shader pack {} in Iris", PACK);
	}
}
