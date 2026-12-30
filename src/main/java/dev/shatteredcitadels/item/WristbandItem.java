package dev.shatteredcitadels.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import dev.shatteredcitadels.map.MapGear;

/** Worn on the left wrist, next to any armour. Right-click puts it on. With a map blueprint in it, the map is always there. */
public class WristbandItem extends DescribedItem {
	public WristbandItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer owner) {
			ItemStack before = MapGear.wrist(player);
			ItemStack band = player.getItemInHand(hand).copyWithCount(1);
			player.getItemInHand(hand).shrink(1);
			MapGear.setWrist(player, band);

			if (!before.isEmpty() && !player.addItem(before)) {
				player.drop(before, false);
			}

			level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1, 1.3F);
			owner.sendOverlayMessage(Component.translatable(MapGear.isLinked(band) ? "message.shatteredcitadels.wrist.on" : "message.shatteredcitadels.wrist.no_map"));
		}

		return InteractionResult.SUCCESS;
	}
}
