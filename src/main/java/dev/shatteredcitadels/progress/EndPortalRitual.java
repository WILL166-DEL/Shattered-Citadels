package dev.shatteredcitadels.progress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.Assault;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.registry.ModBlocks;

/** Opens an End portal where the last boss fell: a few seconds of build-up with a boss bar, then the portal on safe ground. */
public final class EndPortalRitual {
	private static final Map<GlobalPos, ServerBossEvent> BARS = new HashMap<>();
	private static final int CLEAR_ABOVE = 5;

	private EndPortalRitual() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(EndPortalRitual::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BARS.clear());
	}

	/** @param deathPos the block the boss died in. The portal is centred on exactly this column. */
	public static void begin(ServerLevel level, BlockPos deathPos) {
		MinecraftServer server = level.getServer();

		if (level.dimension() == Level.END) {
			// An End portal inside the End leads home, not in.
			Announcer.chat(server, Component.translatable("message.shatteredcitadels.portal_in_end"));
			return;
		}

		KillTracker tracker = KillTracker.get(server);
		List<KillTracker.Ritual> rituals = new ArrayList<>(tracker.rituals());
		rituals.add(new KillTracker.Ritual(GlobalPos.of(level.dimension(), deathPos), Math.max(1, CitadelConfig.get().portal.ritualSeconds * 20)));
		tracker.setRituals(rituals);
		Announcer.chat(server, Component.translatable("message.shatteredcitadels.ritual", deathPos.getX(), deathPos.getY(), deathPos.getZ())
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		Announcer.sound(server, SoundEvents.WARDEN_EMERGE, 1, 0.5F);
	}

	private static void tick(MinecraftServer server) {
		KillTracker tracker = KillTracker.get(server);

		if (tracker.rituals().isEmpty()) {
			return;
		}

		List<KillTracker.Ritual> next = new ArrayList<>();

		for (KillTracker.Ritual ritual : List.copyOf(tracker.rituals())) {
			ServerLevel level = server.getLevel(ritual.place().dimension());

			if (level == null) {
				continue;
			}

			int left = ritual.ticks() - 1;

			if (left > 0) {
				buildUp(server, level, ritual.place(), left);
				next.add(new KillTracker.Ritual(ritual.place(), left));
			} else {
				finish(server, level, ritual.place());
			}
		}

		tracker.setRituals(next);
	}

	private static void buildUp(MinecraftServer server, ServerLevel level, GlobalPos place, int left) {
		float progress = Mth.clamp(1 - left / (CitadelConfig.get().portal.ritualSeconds * 20F), 0, 1);
		ServerBossEvent bar = BARS.computeIfAbsent(place, key -> new ServerBossEvent(UUID.randomUUID(),
				Component.translatable("bossbar.shatteredcitadels.ritual"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS));
		bar.setProgress(progress);
		server.getPlayerList().getPlayers().forEach(bar::addPlayer);

		Vec3 centre = Vec3.atBottomCenterOf(place.pos());
		double radius = 1 + 5 * (1 - progress);

		for (int i = 0; i < 6; i++) {
			double angle = left * 0.18 + i * Mth.TWO_PI / 6;
			Assault.particles(level, ParticleTypes.REVERSE_PORTAL, centre.add(Math.cos(angle) * radius, 0.3 + progress * 3, Math.sin(angle) * radius), 3, 0.1, 0.02);
		}

		if (left % 3 == 0) {
			Assault.line(level, centre, centre.add(0, 40 * progress, 0), 1.2, ParticleTypes.END_ROD);
		}

		if (left % 20 == 0) {
			Assault.sound(level, centre, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5F + progress);
			Assault.warnCircle(level, centre, CitadelConfig.get().portal.safetyRadius, ParticleTypes.WITCH);
		}
	}

	private static void finish(MinecraftServer server, ServerLevel level, GlobalPos place) {
		ServerBossEvent bar = BARS.remove(place);

		if (bar != null) {
			bar.removeAllPlayers();
		}

		BlockPos portal = place(level, place.pos());
		Announcer.sound(server, SoundEvents.END_PORTAL_SPAWN, 1, 1);
		Announcer.title(server, Component.translatable("title.shatteredcitadels.portal").withStyle(ChatFormatting.DARK_PURPLE),
				Component.translatable("title.shatteredcitadels.portal.sub"));
		Announcer.chat(server, Component.translatable("message.shatteredcitadels.portal_open", portal.getX(), portal.getY(), portal.getZ())
				.withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	// ---------------------------------------------------------------- building

	/**
	 * Builds the portal in this column right now.
	 *
	 * @return the block in the middle of the portal
	 */
	public static BlockPos place(ServerLevel level, BlockPos at) {
		BlockPos floor = findFloor(level, at);
		int radius = Mth.clamp(CitadelConfig.get().portal.safetyRadius, 3, 16);

		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				if (x * x + z * z > radius * radius + 1) {
					continue;
				}

				BlockPos column = floor.offset(x, 0, z);

				for (int y = 1; y <= CLEAR_ABOVE; y++) {
					if (!level.getBlockState(column.above(y)).isAir()) {
						level.setBlock(column.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}

				makeSolid(level, column.below());
				makeSolid(level, column);
			}
		}

		for (int side = -1; side <= 1; side++) {
			frame(level, floor.offset(side, 0, -2), Direction.SOUTH);
			frame(level, floor.offset(side, 0, 2), Direction.NORTH);
			frame(level, floor.offset(-2, 0, side), Direction.EAST);
			frame(level, floor.offset(2, 0, side), Direction.WEST);
		}

		for (int x = -3; x <= 3; x += 6) {
			for (int z = -3; z <= 3; z += 6) {
				BlockPos post = floor.offset(x, 0, z);

				if (x * x + z * z <= radius * radius + 1) {
					level.setBlockAndUpdate(post, ModBlocks.WARDED_BRICKS.defaultBlockState());
					level.setBlockAndUpdate(post.above(1), ModBlocks.WARDED_PILLAR.defaultBlockState());
					level.setBlockAndUpdate(post.above(2), ModBlocks.WARDED_PILLAR.defaultBlockState());
					level.setBlockAndUpdate(post.above(3), ModBlocks.WARDED_LAMP.defaultBlockState());
				}
			}
		}

		for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 0, 1))) {
			level.setBlock(pos.immutable(), Blocks.END_PORTAL.defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		KillTracker.get(level.getServer()).addPortal(GlobalPos.of(level.dimension(), floor));
		Vec3 centre = Vec3.atCenterOf(floor);
		Assault.particles(level, ParticleTypes.EXPLOSION_EMITTER, centre.add(0, 1, 0), 1, 0, 0);
		Assault.particles(level, ParticleTypes.END_ROD, centre.add(0, 1, 0), 120, 1.5, 0.35);
		return floor;
	}

	/** Straight down to the first solid block or liquid. Over the void, or too high up, the portal floats where the boss died. */
	private static BlockPos findFloor(ServerLevel level, BlockPos at) {
		int lowest = level.getMinY() + 3;
		int start = Mth.clamp(at.getY(), lowest, level.getMaxY() - CLEAR_ABOVE - 2);

		for (int down = 0; down <= CitadelConfig.get().portal.snapToGroundWithin && start - down >= lowest; down++) {
			BlockPos pos = new BlockPos(at.getX(), start - down, at.getZ());
			BlockState state = level.getBlockState(pos);

			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
				return pos;
			}
		}

		return new BlockPos(at.getX(), Math.max(lowest, start - 1), at.getZ());
	}

	private static void makeSolid(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (!state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(level, pos)) {
			level.setBlock(pos, ModBlocks.WARDED_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	private static void frame(ServerLevel level, BlockPos pos, Direction inwards) {
		level.setBlockAndUpdate(pos, Blocks.END_PORTAL_FRAME.defaultBlockState()
				.setValue(EndPortalFrameBlock.FACING, inwards).setValue(EndPortalFrameBlock.HAS_EYE, true));
	}
}
