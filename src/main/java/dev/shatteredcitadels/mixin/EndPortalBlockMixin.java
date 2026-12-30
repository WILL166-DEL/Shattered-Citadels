package dev.shatteredcitadels.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;

import dev.shatteredcitadels.progress.EndGate;

@Mixin(EndPortalBlock.class)
public abstract class EndPortalBlockMixin {
	/** Keeps players out of the End until their citadels have fallen. The way back home always works. */
	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void shatteredcitadels$lockTheEnd(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<TeleportTransition> cir) {
		if (level.dimension() != Level.END && entity instanceof ServerPlayer player && !EndGate.mayEnterEnd(player)) {
			player.sendOverlayMessage(Component.translatable("message.shatteredcitadels.locked"));
			cir.setReturnValue(null);
		}
	}
}
