package dev.shatteredcitadels.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Shows a small map while it is held. Right-click opens the big one. */
public class CyberMapItem extends DescribedItem {
	/** Set by the client only. */
	public static Runnable openScreen = () -> {
	};

	public CyberMapItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			openScreen.run();
		}

		return InteractionResult.SUCCESS;
	}
}
