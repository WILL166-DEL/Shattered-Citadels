package dev.shatteredcitadels.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import dev.shatteredcitadels.map.MapGear;

/** Right-click a mech to build a map into its cockpit, or right-click the air to build it into a wristband. */
public class MapBlueprintItem extends DescribedItem {
	public MapBlueprintItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer owner) {
			boolean linked = MapGear.link(player);

			if (linked) {
				player.getItemInHand(hand).consume(1, player);
				level.playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1, 1.6F);
			}

			owner.sendOverlayMessage(Component.translatable(linked ? "message.shatteredcitadels.map.linked" : "message.shatteredcitadels.map.no_target"));
		}

		return InteractionResult.SUCCESS;
	}
}
