package dev.shatteredcitadels.registry;

import java.util.EnumMap;
import java.util.Map;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.BossProjectile;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.dragon.AwakenedDragon;

public final class ModEntities {
	private static final Map<BossKind, EntityType<CitadelBoss>> BOSSES = new EnumMap<>(BossKind.class);

	public static final EntityType<BossProjectile> PROJECTILE = register("boss_projectile",
			EntityType.Builder.<BossProjectile>of(BossProjectile::new, MobCategory.MISC)
					.sized(0.8F, 0.8F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());

	/** Same size and tracking range as the vanilla dragon. */
	public static final EntityType<AwakenedDragon> AWAKENED_DRAGON = register("awakened_dragon",
			EntityType.Builder.<AwakenedDragon>of(AwakenedDragon::new, MobCategory.MONSTER)
					.sized(16, 8).clientTrackingRange(10).fireImmune());

	private ModEntities() {
	}

	public static EntityType<CitadelBoss> boss(BossKind kind) {
		return BOSSES.get(kind);
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ShatteredCitadels.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		for (BossKind kind : BossKind.values()) {
			EntityType<CitadelBoss> type = register(kind.id(), EntityType.Builder
					.<CitadelBoss>of((entityType, level) -> new CitadelBoss(entityType, level, kind), MobCategory.MONSTER)
					.sized(kind.width, kind.height)
					.eyeHeight(kind.height * 0.85F)
					.clientTrackingRange(10)
					.updateInterval(2)
					.fireImmune());
			BOSSES.put(kind, type);
			FabricDefaultAttributeRegistry.register(type, CitadelBoss.createAttributes(kind));
		}

		FabricDefaultAttributeRegistry.register(AWAKENED_DRAGON, EnderDragon.createAttributes());
	}
}
