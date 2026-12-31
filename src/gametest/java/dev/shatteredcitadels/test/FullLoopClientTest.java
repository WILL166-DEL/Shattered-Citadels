package dev.shatteredcitadels.test;

import java.util.List;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.block.CitadelSealBlock;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.boss.Move;
import dev.shatteredcitadels.boss.MoveSets;
import dev.shatteredcitadels.dragon.AwakenedDragon;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.progress.KillTracker;
import dev.shatteredcitadels.registry.ModBlocks;

/** Plays the whole mod in the real game: five citadels, every attack, the portal, the dragon, and home again. */
@SuppressWarnings("UnstableApiUsage")
public final class FullLoopClientTest implements FabricClientGameTest {
	private static final int SPACING = 160;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("shatteredcitadels.scenic") != null) {
			ScenicTour.tour(context);
			return;
		}

		realTerrain(context);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			world.getServer().runOnServer(server -> server.setDifficulty(Difficulty.NORMAL, true));
			MapTest.test(context, world);
			BossKind[] order = {BossKind.WORLD_SHATTERER, BossKind.BASTION_COLOSSUS, BossKind.CALDERA_FORGEMASTER, BossKind.STORM_HERALD, BossKind.ABYSSAL_MONOLITH};
			BlockPos death = null;

			for (int i = 0; i < order.length; i++) {
				check(!on(world, server -> EndGate.mayEnterEnd(player(server))), "the End is open before " + order[i]);
				death = citadel(context, world, order[i], new BlockPos((i + 1) * SPACING, 0, 0));
			}

			portal(context, world, death);
			dragon(context, world);
		}
	}

	/** Builds one citadel, wakes its boss by walking up to the seal, sees every attack, and beats it. Returns where it died. */
	private static BlockPos citadel(ClientGameTestContext context, TestSingleplayerContext world, BossKind kind, BlockPos corner) {
		return fight(context, world, kind, build(context, world, kind, corner));
	}

	private static BlockPos build(ClientGameTestContext context, TestSingleplayerContext world, BossKind kind, BlockPos corner) {
		String name = kind.id();
		run(world, server -> {
			ServerPlayer player = player(server);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.teleportTo(corner.getX() + 32, server.overworld().getMinY() + 60, corner.getZ() - 14);
		});
		BlockPos seal = null;

		// The command refuses while the chunks are still loading, so try again until it works.
		for (int attempt = 0; attempt < 12 && seal == null; attempt++) {
			context.waitTicks(60);
			run(world, server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
					"place structure shatteredcitadels:" + name + " " + corner.getX() + " ~ " + corner.getZ()));
			context.waitTicks(10);
			seal = on(world, server -> findSeal(server.overworld(), corner, kind));
		}

		check(seal != null, name + ": no seal, so the four pieces were not joined");
		return seal;
	}

	private static BlockPos fight(ClientGameTestContext context, TestSingleplayerContext world, BossKind kind, BlockPos seal) {
		String name = kind.id();
		check(on(world, server -> server.overworld().getBlockState(seal).getValue(CitadelSealBlock.BOSS)) == kind, name + ": wrong boss in the seal");
		int wards = on(world, server -> count(server.overworld(), seal, 30, pos -> server.overworld().getBlockState(pos).is(ModBlocks.WARDED_BRICKS)
				|| server.overworld().getBlockState(pos).is(ModBlocks.WARDED_PILLAR)));
		check(wards > 60, name + ": only " + wards + " protected blocks");
		check(on(world, server -> count(server.overworld(), seal, 34, pos -> server.overworld().getBlockState(pos).is(Blocks.JIGSAW))) == 0, name + ": jigsaw blocks are left over");
		view(context, world, seal, new Vec3(0, 26, -44), 30);
		context.takeScreenshot("citadel_" + name);

		// Survival, close to the seal: the boss has to come by itself.
		run(world, server -> {
			ServerPlayer player = player(server);
			player.setGameMode(GameType.SURVIVAL);
			player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1_000_000, 4));
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1_000_000));
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1_000_000, 4));
			player.teleportTo(seal.getX() + 0.5, seal.getY(), seal.getZ() - 10);
		});
		boolean came = false;

		for (int i = 0; i < 200 && !came; i++) {
			context.waitTick();
			came = on(world, server -> boss(server) != null);

			if (came) {
				for (int t = 0; t < 26; t++) {
					aim(context, world);
				}

				context.takeScreenshot(name + "_emerging");
			}
		}

		check(came, name + ": the seal did not call its boss");
		context.waitTicks(40);
		int before = on(world, server -> solid(server.overworld(), seal));

		for (Move move : MoveSets.of(kind)) {
			run(world, server -> {
				ServerPlayer player = player(server);
				player.setHealth(player.getMaxHealth());
				player.teleportTo(seal.getX() + 0.5, seal.getY() + 1, seal.getZ() - 11);
				check(boss(server) != null, name + " vanished before " + move.id());
				check(boss(server).forceMove(move.id()), name + " has no " + move.id());
			});
			int until = Math.min(move.duration() - 2, move.windup() + 8);

			for (int t = 0; t < until; t++) {
				aim(context, world);
			}

			context.takeScreenshot(name + "_" + move.id());
			context.waitTicks(move.duration() - until + 32);
		}

		int broken = before - on(world, server -> solid(server.overworld(), seal));
		check(broken > 20, name + " only broke " + broken + " blocks");
		int wardsAfter = on(world, server -> count(server.overworld(), seal, 30, pos -> server.overworld().getBlockState(pos).is(ModBlocks.WARDED_BRICKS)
				|| server.overworld().getBlockState(pos).is(ModBlocks.WARDED_PILLAR)));
		check(wards == wardsAfter, name + " broke " + (wards - wardsAfter) + " protected blocks");

		// The limit per hit: even a huge hit takes only a slice.
		run(world, server -> {
			CitadelBoss boss = boss(server);
			ServerLevel level = server.overworld();
			boss.invulnerableTime = 0;
			boss.hurtServer(level, level.damageSources().playerAttack(player(server)), 100_000);
			check(boss.isAlive() && boss.getHealth() < boss.getMaxHealth() && boss.getHealth() > boss.getMaxHealth() * 0.8, name + " has " + boss.getHealth() + " health after one huge hit");
			boss.setHealth(boss.getMaxHealth() * 0.3F);
		});
		context.waitTicks(3);
		check(on(world, server -> boss(server).phase()) == 3, name + " did not reach phase 3");
		context.waitTicks(120);
		BlockPos death = on(world, server -> {
			CitadelBoss boss = boss(server);
			BlockPos at = boss.blockPosition();
			boss.setHealth(1);
			boss.invulnerableTime = 0;

			for (int i = 0; i < 40 && boss.isAlive(); i++) {
				boss.invulnerableTime = 0;
				boss.hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(player(server)), 50);
			}

			check(!boss.isAlive(), name + " refuses to die");
			return at;
		});
		check(on(world, server -> KillTracker.get(server).progress(EndGate.WORLD).has(kind)), name + ": the kill was not counted");
		context.waitTicks(20);
		context.takeScreenshot("death_" + name);
		context.waitTicks(60);
		check(on(world, server -> boss(server) == null), name + " did not go away after dying");
		ShatteredCitadels.LOGGER.info("TEST: {} done, broke {} blocks", name, broken);
		return death;
	}

	private static void portal(ClientGameTestContext context, TestSingleplayerContext world, BlockPos death) {
		check(on(world, server -> EndGate.mayEnterEnd(player(server))), "four bosses are dead but the End is still locked");
		context.waitTicks(160);
		BlockPos portal = on(world, server -> {
			for (int y = death.getY() + 2; y > death.getY() - 24; y--) {
				BlockPos pos = new BlockPos(death.getX(), y, death.getZ());

				if (server.overworld().getBlockState(pos).is(Blocks.END_PORTAL)) {
					return pos;
				}
			}

			return null;
		});
		check(portal != null, "no portal in the column where the last boss died, " + death);
		run(world, server -> player(server).setGameMode(GameType.CREATIVE));
		view(context, world, portal, new Vec3(0, 8, -11), 35);
		context.takeScreenshot("portal");
		run(world, server -> {
			player(server).setGameMode(GameType.SURVIVAL);
			player(server).teleportTo(portal.getX() + 0.5, portal.getY() + 0.8, portal.getZ() + 0.5);
		});
		boolean arrived = false;

		for (int i = 0; i < 400 && !arrived; i++) {
			context.waitTick();
			arrived = on(world, server -> player(server).level().dimension() == Level.END);
		}

		check(arrived, "the portal did not lead to the End");
	}

	private static void dragon(ClientGameTestContext context, TestSingleplayerContext world) {
		boolean awake = false;

		for (int i = 0; i < 1200 && !awake; i++) {
			context.waitTick();
			awake = on(world, server -> awakened(server) != null);
		}

		check(awake, "no Awakened Dragon in the End");
		context.waitTicks(40);
		check(on(world, server -> end(server).getDragons().size()) == 1, "there is more than one dragon");
		check(on(world, server -> awakened(server).isShielded()), "the dragon has no crystal shield");
		run(world, server -> {
			ServerPlayer player = player(server);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.teleportTo(0.5, 100, 45);
		});

		for (int shot = 0; shot < 4; shot++) {
			for (int t = 0; t < 50; t++) {
				aim(context, world);
			}

			context.takeScreenshot("dragon_flying_" + shot);
		}

		run(world, server -> {
			ServerPlayer player = player(server);
			player.setGameMode(GameType.SURVIVAL);
			BlockPos top = end(server).getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(30, 0, 0));
			player.teleportTo(30.5, top.getY() + 1, 0.5);
		});

		for (AwakenedDragon.Stage stage : AwakenedDragon.Stage.values()) {
			for (int round = 0; round < 6; round++) {
				run(world, server -> {
					ServerPlayer player = player(server);
					player.setHealth(player.getMaxHealth());

					if (player.getY() < 40) {
						player.teleportTo(30.5, end(server).getHeight(Heightmap.Types.MOTION_BLOCKING, 30, 0) + 1, 0.5);
					}

					awakened(server).attack(end(server), player);
				});

				for (int t = 0; t < 70; t++) {
					aim(context, world);
				}

				if (round % 2 == 0) {
					context.takeScreenshot("dragon_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + round);
				}
			}

			int lowest = on(world, server -> (int) player(server).getY());
			check(lowest > 45, "the dragon dug the player down to " + lowest);
			check(on(world, server -> awakened(server) != null && awakened(server).stage() == stage), "the dragon left " + stage + " too early");

			if (stage != AwakenedDragon.Stage.CATACLYSM) {
				run(world, server -> awakened(server).setHealth(awakened(server).getMaxHealth() * (stage == AwakenedDragon.Stage.CRYSTAL_AEGIS ? 0.6F : 0.3F)));
				context.waitTicks(90);
			}
		}

		run(world, server -> awakened(server).startDying());
		boolean dead = false;

		for (int i = 0; i < 2400 && !dead; i++) {
			context.waitTick();
			dead = on(world, server -> KillTracker.get(server).anyDragonSlain());

			if (i == 200) {
				context.takeScreenshot("dragon_death");
			}
		}

		check(dead, "the dragon did not finish dying");
		context.waitTicks(40);
		check(on(world, server -> count(end(server), new BlockPos(0, 50, 0), 12, pos -> end(server).getBlockState(pos).is(Blocks.END_PORTAL))) >= 12, "the exit portal did not open");
		check(on(world, server -> end(server).getDragons().isEmpty()), "a dragon is left");
		context.waitTicks(100);
		check(on(world, server -> end(server).getDragons().isEmpty()), "the dragon came back");
		ShatteredCitadels.LOGGER.info("TEST: the whole loop works");
	}

	/** A normal world, to see that the citadels really generate and fit into the land. */
	private static void realTerrain(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
			int found = 0;

			for (BossKind kind : BossKind.values()) {
				BlockPos start = on(world, server -> server.overworld().findNearestMapStructure(net.minecraft.tags.TagKey.create(
						net.minecraft.core.registries.Registries.STRUCTURE, ShatteredCitadels.id(kind.id())), server.overworld().getRespawnData().pos(), 24, false));
				ShatteredCitadels.LOGGER.info("TEST: {} generates at {}", kind.id(), start);

				if (start == null) {
					continue;
				}

				found++;
				run(world, server -> {
					ServerPlayer player = player(server);
					player.setGameMode(GameType.SPECTATOR);
					player.teleportTo(start.getX() + 8, 150, start.getZ() + 8);
				});
				context.waitTicks(200);
				BlockPos seal = on(world, server -> findSeal(server.overworld(), start, kind));
				check(seal != null, kind.id() + " generated without a seal near " + start);
				view(context, world, seal, new Vec3(0, 40, -62), 33);
				context.takeScreenshot("terrain_" + kind.id());
			}

			check(found >= 4, "only " + found + " citadels exist in this world");
			MapTest.survey(context, world);
		}
	}

	// ---------------------------------------------------------------- helpers

	interface OnServer<T> {
		T get(MinecraftServer server);
	}

	interface Step {
		void run(MinecraftServer server);
	}

	static <T> T on(TestSingleplayerContext world, OnServer<T> question) {
		return world.getServer().computeOnServer(question::get);
	}

	static void run(TestSingleplayerContext world, Step step) {
		world.getServer().runOnServer(step::run);
	}

	static void view(ClientGameTestContext context, TestSingleplayerContext world, BlockPos middle, Vec3 offset, int pitch) {
		run(world, server -> {
			ServerPlayer player = player(server);
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.teleportTo(middle.getX() + 0.5 + offset.x, middle.getY() + offset.y, middle.getZ() + 0.5 + offset.z);
		});
		context.waitTicks(20);
		context.getInput().lookAt(0, pitch);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(10);
	}

	/** One tick, looking at the boss or the dragon. */
	static void aim(ClientGameTestContext context, TestSingleplayerContext world) {
		float[] look = on(world, server -> {
			Entity target = boss(server) != null ? boss(server) : awakened(server);

			if (target == null) {
				return new float[] {0, 0};
			}

			Vec3 way = target.getBoundingBox().getCenter().subtract(player(server).getEyePosition());
			return new float[] {(float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))};
		});
		context.getInput().lookAt(look[0], look[1]);
		context.waitTick();
	}

	static BlockPos findSeal(ServerLevel level, BlockPos corner, BossKind kind) {
		for (int x = -80; x < 80; x++) {
			for (int z = -80; z < 80; z++) {
				if (!level.isLoaded(corner.offset(x, 0, z))) {
					continue;
				}

				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, corner.getX() + x, corner.getZ() + z);

				for (int y = top; y > top - 40; y--) {
					BlockPos pos = new BlockPos(corner.getX() + x, y, corner.getZ() + z);

					if (level.getBlockState(pos).is(ModBlocks.CITADEL_SEAL) && level.getBlockState(pos).getValue(CitadelSealBlock.BOSS) == kind) {
						return pos;
					}
				}
			}
		}

		return null;
	}

	private static int count(ServerLevel level, BlockPos middle, int radius, Predicate<BlockPos> what) {
		int count = 0;

		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, -4, -radius), middle.offset(radius, 32, radius))) {
			count += what.test(pos) ? 1 : 0;
		}

		return count;
	}

	private static int solid(ServerLevel level, BlockPos seal) {
		return count(level, seal, 34, pos -> !level.getBlockState(pos).isAir());
	}

	static CitadelBoss boss(MinecraftServer server) {
		for (Entity entity : player(server).level().getAllEntities()) {
			if (entity instanceof CitadelBoss boss && boss.isAlive()) {
				return boss;
			}
		}

		return null;
	}

	private static ServerLevel end(MinecraftServer server) {
		return server.getLevel(Level.END);
	}

	private static AwakenedDragon awakened(MinecraftServer server) {
		List<? extends EnderDragon> dragons = end(server).getDragons();
		return !dragons.isEmpty() && dragons.getFirst() instanceof AwakenedDragon dragon ? dragon : null;
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
