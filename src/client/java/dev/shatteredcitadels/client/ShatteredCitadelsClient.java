package dev.shatteredcitadels.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.client.look.RealisticLook;
import dev.shatteredcitadels.client.map.MapIcons;
import dev.shatteredcitadels.client.map.MapScanner;
import dev.shatteredcitadels.client.map.MapScreen;
import dev.shatteredcitadels.client.map.Minimap;
import dev.shatteredcitadels.client.map.SurveyMap;
import dev.shatteredcitadels.client.model.BossGeometry;
import dev.shatteredcitadels.client.model.BossModel;
import dev.shatteredcitadels.client.model.RockModel;
import dev.shatteredcitadels.client.render.AwakenedDragonRenderer;
import dev.shatteredcitadels.client.render.BossProjectileRenderer;
import dev.shatteredcitadels.client.render.BossRenderer;
import dev.shatteredcitadels.client.render.WristbandLayer;
import dev.shatteredcitadels.item.CyberMapItem;
import dev.shatteredcitadels.map.MapGear;
import dev.shatteredcitadels.map.CitadelAtlas;
import dev.shatteredcitadels.map.MapMarkers;
import dev.shatteredcitadels.map.WorldSurvey;
import dev.shatteredcitadels.registry.ModEntities;

public final class ShatteredCitadelsClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ShatteredCitadels.id("main"));
	public static final KeyMapping MAP_KEY = key("map", InputConstants.KEY_M);
	private static final KeyMapping LOOK_KEY = key("look", InputConstants.KEY_K);

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.shatteredcitadels." + name, InputConstants.Type.KEYSYM, code, CATEGORY));
	}

	@Override
	public void onInitializeClient() {
		ClientConfig.load();

		for (BossKind kind : BossKind.values()) {
			ModelLayerRegistry.registerModelLayer(BossModel.layer(kind), () -> BossGeometry.create(kind));
			EntityRenderers.register(ModEntities.boss(kind), context -> new BossRenderer(context, kind));
		}

		ModelLayerRegistry.registerModelLayer(RockModel.LAYER, RockModel::create);
		EntityRenderers.register(ModEntities.PROJECTILE, BossProjectileRenderer::new);
		EntityRenderers.register(ModEntities.AWAKENED_DRAGON, AwakenedDragonRenderer::new);
		CitadelBoss.effects = new ScreenShake();

		ModelLayerRegistry.registerModelLayer(WristbandLayer.LAYER, WristbandLayer::create);
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) {
				helper.register(new WristbandLayer(avatar, context.bakeLayer(WristbandLayer.LAYER)));
			}
		});

		Minimap.init();
		CyberMapItem.openScreen = () -> Minecraft.getInstance().setScreen(new MapScreen());
		ClientPlayNetworking.registerGlobalReceiver(MapMarkers.Payload.TYPE, (payload, context) -> MapIcons.markers = payload.markers());
		ClientPlayNetworking.registerGlobalReceiver(CitadelAtlas.Payload.TYPE, (payload, context) -> MapIcons.addSites(payload));
		ClientPlayNetworking.registerGlobalReceiver(WorldSurvey.Answer.TYPE, (payload, context) -> SurveyMap.receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
			MapScanner.leave();
			MapIcons.reset();
			SurveyMap.reset();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(ShatteredCitadelsClient::tick);
	}

	private static void tick(Minecraft client) {
		ScreenShake.tick();
		MapScanner.tick(client);
		SurveyMap.tick(client);

		while (MAP_KEY.consumeClick()) {
			if (client.player != null && client.screen == null) {
				if (MapGear.access(client.player) == MapGear.Access.NONE) {
					client.player.sendOverlayMessage(Component.translatable("message.shatteredcitadels.map.none"));
				} else {
					client.setScreen(new MapScreen());
				}
			}
		}

		while (LOOK_KEY.consumeClick()) {
			ClientConfig.get().realisticLook = !ClientConfig.get().realisticLook;
			ClientConfig.save();

			if (client.player != null) {
				client.player.sendOverlayMessage(Component.translatable(ClientConfig.get().realisticLook
						? RealisticLook.isRunning() ? "message.shatteredcitadels.look.on" : "message.shatteredcitadels.look.iris" : "message.shatteredcitadels.look.off"));
			}
		}
	}
}
