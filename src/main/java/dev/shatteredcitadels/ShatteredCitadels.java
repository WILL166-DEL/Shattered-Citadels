package dev.shatteredcitadels;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

import dev.shatteredcitadels.command.CitadelsCommand;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.dragon.DragonReplacer;
import dev.shatteredcitadels.map.MapGear;
import dev.shatteredcitadels.map.MapMarkers;
import dev.shatteredcitadels.progress.BossDeathListener;
import dev.shatteredcitadels.progress.EndPortalRitual;
import dev.shatteredcitadels.registry.ModBlocks;
import dev.shatteredcitadels.registry.ModEntities;

public final class ShatteredCitadels implements ModInitializer {
	public static final String MOD_ID = "shatteredcitadels";
	public static final Logger LOGGER = LoggerFactory.getLogger("ShatteredCitadels");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		CitadelConfig.load();
		ModEntities.init();
		ModBlocks.init();
		MapGear.init();
		MapMarkers.init();
		BossDeathListener.init();
		EndPortalRitual.init();
		DragonReplacer.init();
		CitadelsCommand.register();
		LOGGER.info("ShatteredCitadels ready");
	}
}
