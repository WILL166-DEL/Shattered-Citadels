package dev.shatteredcitadels.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import dev.shatteredcitadels.map.MapGear;

/** An item that says in its tooltip how to use it. */
public class DescribedItem extends Item {
	public DescribedItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable(getDescriptionId() + ".use").withStyle(ChatFormatting.GRAY));

		if (MapGear.isLinked(stack)) {
			lines.accept(Component.translatable("tooltip.shatteredcitadels.linked").withStyle(ChatFormatting.AQUA));
		}
	}
}
