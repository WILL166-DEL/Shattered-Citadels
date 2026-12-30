package dev.shatteredcitadels.client.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import dev.shatteredcitadels.client.ScreenShake;
import dev.shatteredcitadels.client.look.RealisticLook;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZLnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;)V"))
	private void shatteredcitadels$contactShadows(CallbackInfo info) {
		RealisticLook.afterWorld(resourcePool);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
	private void shatteredcitadels$grade(DeltaTracker delta, boolean advance, CallbackInfo info) {
		RealisticLook.afterHand(resourcePool);
	}

	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void shatteredcitadels$shake(CameraRenderState camera, PoseStack pose, CallbackInfo info) {
		ScreenShake.apply(pose, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
	}
}
