package dev.shatteredcitadels.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.entity.EntityTypeTest;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	/** Vanilla only lists dragons of its own type here. Without this the End would think its dragon is gone and make another. */
	@Inject(method = "getDragons", at = @At("HEAD"), cancellable = true)
	private void shatteredcitadels$includeAwakened(CallbackInfoReturnable<List<? extends EnderDragon>> cir) {
		cir.setReturnValue(((ServerLevel) (Object) this).getEntities(EntityTypeTest.forClass(EnderDragon.class), LivingEntity::isAlive));
	}
}
