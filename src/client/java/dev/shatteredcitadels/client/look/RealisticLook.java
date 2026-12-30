package dev.shatteredcitadels.client.look;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.client.ClientConfig;

/**
 * The look that is built into the mod and needs nothing else: soft contact shadows, glow around bright things, richer colours.
 * It steps aside while a shader pack is running in Iris, which does all of this better.
 */
public final class RealisticLook {
	private static final Identifier DEPTH = ShatteredCitadels.id("contact_shadows");
	private static final Identifier GRADE = ShatteredCitadels.id("realistic");
	private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");
	private static boolean broken;

	private RealisticLook() {
	}

	/** After the world, before the hand: the only moment when the depth of the world is available. */
	public static void afterWorld(GraphicsResourceAllocator pool) {
		run(DEPTH, pool);
	}

	/** After everything in the world, before the interface. */
	public static void afterHand(GraphicsResourceAllocator pool) {
		run(GRADE, pool);
	}

	private static void run(Identifier id, GraphicsResourceAllocator pool) {
		Minecraft client = Minecraft.getInstance();

		if (broken || client.level == null || !ClientConfig.get().realisticLook || IRIS && IrisBridge.isPackActive()) {
			return;
		}

		try {
			PostChain chain = client.getShaderManager().getPostChain(id, LevelTargetBundle.MAIN_TARGETS);

			if (chain != null) {
				chain.process(client.getMainRenderTarget(), pool);
			}
		} catch (RuntimeException e) {
			// Better plain than no picture at all, for example on phones.
			broken = true;
			ShatteredCitadels.LOGGER.warn("This device cannot show the realistic look, so it is switched off", e);
		}
	}

	public static boolean isRunning() {
		return !broken && ClientConfig.get().realisticLook && !(IRIS && IrisBridge.isPackActive());
	}
}
