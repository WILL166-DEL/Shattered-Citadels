package dev.shatteredcitadels.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.progress.EndGate;

/** Right-click: distance and direction to the next citadel the player has not beaten. Sneak and right-click: the one after that. */
public class CitadelCompassItem extends Item {
	private static final String[] DIRECTIONS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};
	private static final int SEARCH_RADIUS = 24;

	public CitadelCompassItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel) || !(user instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}

		player.getCooldowns().addCooldown(player.getItemInHand(hand), 60);
		List<BossKind> open = new ArrayList<>();

		for (BossKind kind : BossKind.values()) {
			if (!EndGate.hasBeaten(player, kind) && (kind.gatekeeper || CitadelConfig.get().gate.extraBossEnabled)) {
				open.add(kind);
			}
		}

		if (open.isEmpty()) {
			player.sendSystemMessage(Component.translatable("message.shatteredcitadels.compass.done"));
			return InteractionResult.SUCCESS;
		}

		BossKind kind = open.get(player.isShiftKeyDown() ? Math.min(1, open.size() - 1) : 0);
		BlockPos found = serverLevel.findNearestMapStructure(TagKey.create(Registries.STRUCTURE, ShatteredCitadels.id(kind.id())), player.blockPosition(), SEARCH_RADIUS, false);

		if (found == null) {
			player.sendSystemMessage(Component.translatable("message.shatteredcitadels.compass.none", kind.citadelName()));
		} else {
			// The start is the north-west corner; the middle depends on how the build was turned, so this is close enough.
			double dx = found.getX() - player.getX();
			double dz = found.getZ() - player.getZ();
			int direction = Math.floorMod(Math.round((float) (Math.toDegrees(Math.atan2(-dx, dz)) / 45)), 8);
			player.sendSystemMessage(Component.translatable("message.shatteredcitadels.compass.found", kind.citadelName(), (int) Math.hypot(dx, dz),
					Component.translatable("direction.shatteredcitadels." + DIRECTIONS[direction]), found.getX(), found.getZ()));
		}

		level.playSound(null, player.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 0.8F);
		return InteractionResult.SUCCESS;
	}
}
