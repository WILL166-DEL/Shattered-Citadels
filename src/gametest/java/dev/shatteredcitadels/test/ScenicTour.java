package dev.shatteredcitadels.test;

import static dev.shatteredcitadels.test.FullLoopClientTest.boss;
import static dev.shatteredcitadels.test.FullLoopClientTest.on;
import static dev.shatteredcitadels.test.FullLoopClientTest.player;
import static dev.shatteredcitadels.test.FullLoopClientTest.run;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;

/** Pictures only: the shader pack by day, at dusk, at night, at the water, in the Nether and in the End, and every boss close up. */
@SuppressWarnings("UnstableApiUsage")
final class ScenicTour {
	private ScenicTour() {
	}

	static void tour(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			command(world, "time set 4000");
			command(world, "gamerule minecraft:advance_time false");
			int x = 40;

			for (BossKind kind : BossKind.values()) {
				int at = x;
				portrait(context, world, kind, at);
				x += 40;
			}
		}

		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(settings -> settings.setSeed("26120")).create()) {
			command(world, "gamerule minecraft:advance_time false");
			command(world, "gamerule minecraft:advance_weather false");
			command(world, "weather clear");
			run(world, server -> player(server).setGameMode(GameType.SPECTATOR));
			BlockPos start = on(world, server -> server.overworld().getRespawnData().pos());
			shots(context, world, start, "land");
			BlockPos sea = on(world, server -> {
				var found = server.overworld().findClosestBiome3d(biome -> biome.is(net.minecraft.world.level.biome.Biomes.RIVER)
						|| biome.is(net.minecraft.world.level.biome.Biomes.BEACH), start, 3000, 32, 64);
				return found == null ? start : found.getFirst();
			});
			shots(context, world, sea, "water");
			command(world, "execute in minecraft:the_nether run tp @p 0 70 0");
			context.waitTicks(160);
			context.takeScreenshot("nether");
			command(world, "execute in minecraft:the_end run tp @p 0 95 70 180 20");
			context.waitTicks(160);
			context.takeScreenshot("end");
		}
	}

	private static void shots(ClientGameTestContext context, TestSingleplayerContext world, BlockPos at, String name) {
		run(world, server -> player(server).teleportTo(at.getX(), 100, at.getZ()));
		context.waitTicks(100);
		run(world, server -> player(server).teleportTo(at.getX(), server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 7, at.getZ()));
		int[] times = {3500, 12100, 18000};
		String[] names = {"day", "dusk", "night"};

		for (int i = 0; i < 3; i++) {
			command(world, "time set " + times[i]);
			context.getInput().lookAt(i == 1 ? 90 : 40, 12);
			context.waitTicks(40);
			world.getClientLevel().waitForChunksRender();
			context.takeScreenshot(name + "_" + names[i]);
		}
	}

	private static void portrait(ClientGameTestContext context, TestSingleplayerContext world, BossKind kind, int x) {
		run(world, server -> {
			ServerPlayer player = player(server);
			player.setGameMode(GameType.CREATIVE);
			double y = server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, x, 0);
			CitadelBoss boss = CitadelBoss.summon(server.overworld(), kind, new Vec3(x, y + (kind.flying ? 1.5 : 0), 0), null);
			boss.setYBodyRot(180);
			boss.setYHeadRot(180);
			player.teleportTo(x + 3, y + 1, -9);
		});
		context.getInput().lookAt(18, -6);
		context.waitTicks(80);
		world.getClientLevel().waitForChunksRender();
		context.takeScreenshot("portrait_" + kind.id());
		run(world, server -> {
			Entity boss = boss(server);

			if (boss != null) {
				boss.discard();
			}
		});
	}

	private static void command(TestSingleplayerContext world, String command) {
		run(world, server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}
}
