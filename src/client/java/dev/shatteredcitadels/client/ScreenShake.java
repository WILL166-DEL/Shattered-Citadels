package dev.shatteredcitadels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import dev.shatteredcitadels.boss.CitadelBoss;

/** Makes weight something you feel: the camera trembles with steps and blows, less with distance. */
public final class ScreenShake implements CitadelBoss.Effects {
	private static final double RANGE = 34;
	private static float strength;

	static void tick() {
		strength *= 0.82F;
	}

	private static void add(CitadelBoss boss, float amount) {
		Player player = Minecraft.getInstance().player;

		if (player != null) {
			float near = (float) Mth.clamp(1 - Math.sqrt(player.distanceToSqr(boss)) / RANGE, 0, 1);
			strength = Math.min(1.4F, strength + amount * near);
		}
	}

	@Override
	public void impact(CitadelBoss boss, float amount) {
		add(boss, amount);
		dust(boss, 40, boss.getBbWidth());
	}

	@Override
	public void footstep(CitadelBoss boss) {
		add(boss, 0.16F);
		dust(boss, 12, boss.getBbWidth() * 0.4);
		boss.level().playLocalSound(boss.getX(), boss.getY(), boss.getZ(), SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 1.6F, 0.45F, false);
		boss.level().playLocalSound(boss.getX(), boss.getY(), boss.getZ(), SoundEvents.WARDEN_STEP, SoundSource.HOSTILE, 1.2F, 0.7F, false);
	}

	private static void dust(CitadelBoss boss, int count, double spread) {
		BlockPos below = BlockPos.containing(boss.getX(), boss.getY() - 0.3, boss.getZ());
		BlockState state = boss.level().getBlockState(below);

		if (state.getRenderShape() == RenderShape.INVISIBLE) {
			return;
		}

		var random = boss.getRandom();

		for (int i = 0; i < count; i++) {
			double x = (random.nextDouble() - 0.5) * 2 * spread;
			double z = (random.nextDouble() - 0.5) * 2 * spread;
			boss.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), boss.getX() + x, boss.getY() + 0.1, boss.getZ() + z, x * 0.3, 0.25, z * 0.3);
		}
	}

	public static void apply(PoseStack pose, float partialTick) {
		if (strength < 0.01F || !ClientConfig.get().screenShake) {
			return;
		}

		float time = (Minecraft.getInstance().player == null ? 0 : Minecraft.getInstance().player.tickCount) + partialTick;
		float amount = strength * Mth.lerp(partialTick, 1, 0.82F) * 1.9F;
		pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 2.3F) * amount));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 1.7F + 1) * amount * 0.8F));
	}
}
