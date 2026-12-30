package dev.shatteredcitadels.map;

import com.mojang.serialization.Codec;
import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.registry.ModBlocks;

/** The Cybernetic Map and everything it can be built into: who has one, and how it gets there. */
public final class MapGear {
	/** Works with IronVanguardMechs without needing it. Data packs can add other vehicles to the tag. */
	private static final String MECH_MOD = "ironvanguardmechs";
	private static final TagKey<EntityType<?>> VEHICLES = TagKey.create(Registries.ENTITY_TYPE, ShatteredCitadels.id("map_vehicles"));

	/** On a wristband: a map blueprint is built in. */
	public static final DataComponentType<Boolean> LINKED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ShatteredCitadels.id("map_linked"),
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

	private static final AttachmentType<Boolean> RECEIVED = AttachmentRegistry.create(ShatteredCitadels.id("received_map"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());
	/** What a player wears on the wrist. Everyone can see it. */
	private static final AttachmentType<ItemStack> WRIST = AttachmentRegistry.create(ShatteredCitadels.id("wrist"),
			builder -> builder.persistent(ItemStack.OPTIONAL_CODEC).copyOnDeath().syncWith(ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final AttachmentType<Boolean> VEHICLE_MAP = AttachmentRegistry.create(ShatteredCitadels.id("vehicle_map"),
			builder -> builder.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	private MapGear() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			ServerPlayer player = listener.player;

			if (CitadelConfig.get().map.giveOnFirstJoin && !player.getAttachedOrElse(RECEIVED, false)) {
				player.setAttached(RECEIVED, true);
				give(player);
				player.sendSystemMessage(Component.translatable("message.shatteredcitadels.map.welcome"));
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
			if (!alive && CitadelConfig.get().map.giveOnRespawn && access(player) == Access.NONE) {
				give(player);
			}
		});

		// Before the vehicle's own reaction, which would be to climb in.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				player.getItemInHand(hand).is(ModBlocks.MAP_BLUEPRINT) && !player.isSpectator() && isVehicle(entity)
						? fit(player, entity, player.getItemInHand(hand)) : InteractionResult.PASS);

		// A mech that is destroyed or packed up gives the blueprint back.
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy() && hasMap(entity)) {
				Vec3 at = entity.position();
				level.getServer().execute(() -> level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.5, at.z, new ItemStack(ModBlocks.MAP_BLUEPRINT))));
			}
		});
	}

	private static void give(ServerPlayer player) {
		ItemStack map = new ItemStack(ModBlocks.CYBER_MAP);

		if (!player.getInventory().add(map)) {
			player.drop(map, false);
		}
	}

	// ---------------------------------------------------------------- vehicles

	public static boolean isVehicle(Entity entity) {
		return entity instanceof LivingEntity && !(entity instanceof Player) && (entity.getType().builtInRegistryHolder().is(VEHICLES)
				|| BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(MECH_MOD));
	}

	public static boolean hasMap(Entity vehicle) {
		return vehicle.getAttachedOrElse(VEHICLE_MAP, false);
	}

	/** Puts the blueprint into the vehicle, or takes it out again when sneaking. */
	private static InteractionResult fit(Player player, Entity vehicle, ItemStack blueprint) {
		if (player.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		ServerPlayer owner = (ServerPlayer) player;

		if (hasMap(vehicle)) {
			if (player.isShiftKeyDown()) {
				vehicle.setAttached(VEHICLE_MAP, false);
				ItemStack back = new ItemStack(ModBlocks.MAP_BLUEPRINT);

				if (!player.addItem(back)) {
					player.drop(back, false);
				}

				owner.sendOverlayMessage(Component.translatable("message.shatteredcitadels.map.removed", vehicle.getDisplayName()));
			} else {
				owner.sendOverlayMessage(Component.translatable("message.shatteredcitadels.map.already", vehicle.getDisplayName()));
			}

			return InteractionResult.SUCCESS;
		}

		vehicle.setAttached(VEHICLE_MAP, true);
		blueprint.consume(1, player);
		player.level().playSound(null, vehicle.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1, 1.4F);
		owner.sendOverlayMessage(Component.translatable("message.shatteredcitadels.map.fitted", vehicle.getDisplayName()));
		return InteractionResult.SUCCESS;
	}

	// ---------------------------------------------------------------- wristband

	public static ItemStack wrist(Player player) {
		return player.getAttachedOrElse(WRIST, ItemStack.EMPTY);
	}

	public static void setWrist(Player player, ItemStack stack) {
		player.setAttached(WRIST, stack);
	}

	public static boolean isLinked(ItemStack wristband) {
		return wristband.is(ModBlocks.WRISTBAND) && wristband.getOrDefault(LINKED, false);
	}

	/** Builds the blueprint into the wristband on the wrist, or else into the first one in the inventory. */
	public static boolean link(Player player) {
		ItemStack worn = wrist(player);

		if (worn.is(ModBlocks.WRISTBAND) && !isLinked(worn)) {
			ItemStack linked = worn.copy();
			linked.set(LINKED, true);
			setWrist(player, linked);
			return true;
		}

		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);

			if (stack.is(ModBlocks.WRISTBAND) && !isLinked(stack)) {
				stack.set(LINKED, true);
				return true;
			}
		}

		return false;
	}

	/** Takes the wristband off and gives it back. */
	public static void unequip(ServerPlayer player) {
		ItemStack worn = wrist(player);

		if (!worn.isEmpty()) {
			setWrist(player, ItemStack.EMPTY);

			if (!player.addItem(worn)) {
				player.drop(worn, false);
			}
		}
	}

	// ---------------------------------------------------------------- who may see a map

	public enum Access {
		NONE,
		/** Somewhere in the inventory: the key opens the big map. */
		CARRIED,
		/** In the hand, on the wrist or in the cockpit: the small map is on the screen too. */
		ACTIVE
	}

	public static Access access(@Nullable Player player) {
		if (player == null) {
			return Access.NONE;
		}

		if (isLinked(wrist(player)) || player.getMainHandItem().is(ModBlocks.CYBER_MAP) || player.getOffhandItem().is(ModBlocks.CYBER_MAP)
				|| player.getVehicle() != null && hasMap(player.getVehicle())) {
			return Access.ACTIVE;
		}

		return player.getInventory().contains(stack -> stack.is(ModBlocks.CYBER_MAP)) ? Access.CARRIED : Access.NONE;
	}
}
