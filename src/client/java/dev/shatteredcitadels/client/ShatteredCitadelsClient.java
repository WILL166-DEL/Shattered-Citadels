package dev.shatteredcitadels.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.client.model.BossGeometry;
import dev.shatteredcitadels.client.model.BossModel;
import dev.shatteredcitadels.client.model.RockModel;
import dev.shatteredcitadels.client.render.AwakenedDragonRenderer;
import dev.shatteredcitadels.client.render.BossProjectileRenderer;
import dev.shatteredcitadels.client.render.BossRenderer;
import dev.shatteredcitadels.registry.ModEntities;

public final class ShatteredCitadelsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		for (BossKind kind : BossKind.values()) {
			ModelLayerRegistry.registerModelLayer(BossModel.layer(kind), () -> BossGeometry.create(kind));
			EntityRenderers.register(ModEntities.boss(kind), context -> new BossRenderer(context, kind));
		}

		ModelLayerRegistry.registerModelLayer(RockModel.LAYER, RockModel::create);
		EntityRenderers.register(ModEntities.PROJECTILE, BossProjectileRenderer::new);
		EntityRenderers.register(ModEntities.AWAKENED_DRAGON, AwakenedDragonRenderer::new);
	}
}
