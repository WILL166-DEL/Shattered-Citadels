package dev.shatteredcitadels.test;

import static dev.shatteredcitadels.test.FullLoopClientTest.check;
import static dev.shatteredcitadels.test.FullLoopClientTest.on;
import static dev.shatteredcitadels.test.FullLoopClientTest.player;
import static dev.shatteredcitadels.test.FullLoopClientTest.run;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.client.map.MapIcons;
import dev.shatteredcitadels.client.map.MapScanner;
import dev.shatteredcitadels.client.map.MapScreen;
import dev.shatteredcitadels.client.map.SurveyMap;
import dev.shatteredcitadels.map.MapGear;
import dev.shatteredcitadels.registry.ModBlocks;

/** The map from the first join to the wristband and the vehicle. A horse stands in for a mech (see the tag in the test resources). */
@SuppressWarnings("UnstableApiUsage")
final class MapTest {
	private MapTest() {
	}

	/** The whole world on the map, in every dimension, without walking anywhere. */
	static void survey(ClientGameTestContext context, TestSingleplayerContext world) {
		run(world, server -> player(server).getInventory().setItem(player(server).getInventory().getSelectedSlot(), new ItemStack(ModBlocks.CYBER_MAP)));
		look(context, "overworld", 0);
		double[] difference = context.computeOnClient(client -> SurveyMap.compare());
		ShatteredCitadels.LOGGER.info("TEST: survey against real land: {} points, mean {}, error {}", (int) difference[0], difference[1], difference[2]);
		check(difference[0] > 500 && difference[2] < 14, "the calculated land does not match the real one");
		int sites = context.computeOnClient(client -> MapIcons.sites());
		ShatteredCitadels.LOGGER.info("TEST: {} citadels on the map", sites);
		check(sites > 8, "too few citadels on the map: " + sites);
		run(world, server -> player(server).setGameMode(net.minecraft.world.level.GameType.SPECTATOR));

		for (String dimension : new String[] {"the_nether", "the_end"}) {
			run(world, server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
					"execute in minecraft:" + dimension + " run tp @p 0 80 0"));
			context.waitTicks(60);
			check(context.computeOnClient(client -> client.level.dimension().identifier().getPath()).equals(dimension), "not in " + dimension);
			look(context, dimension, 200);
			double[] here = context.computeOnClient(client -> SurveyMap.compare());
			ShatteredCitadels.LOGGER.info("TEST: {} against real land: {} points, mean {}, error {}", dimension, (int) here[0], here[1], here[2]);
		}
	}

	private static void look(ClientGameTestContext context, String name, int extraTicks) {
		context.waitTicks(120);
		context.runOnClient(client -> client.setScreen(new MapScreen()));
		wait(context, name);
		context.waitTicks(extraTicks + 300);
		context.takeScreenshot("survey_" + name);

		for (int i = 0; i < 3; i++) {
			context.runOnClient(client -> client.screen.mouseScrolled(100, 100, 0, -1));
		}

		wait(context, name);
		context.takeScreenshot("survey_" + name + "_far");

		for (int i = 0; i < 3; i++) {
			context.runOnClient(client -> client.screen.mouseScrolled(100, 100, 0, 1));
		}

		context.runOnClient(client -> client.setScreen(null));
	}

	private static void wait(ClientGameTestContext context, String name) {
		long start = System.currentTimeMillis();
		context.waitTicks(20);
		context.waitFor(client -> !SurveyMap.isWaiting() && SurveyMap.size() > 5, 3000);
		context.waitTicks(20);
		ShatteredCitadels.LOGGER.info("TEST: survey of {} took {} ms, {} tiles", name, System.currentTimeMillis() - start, context.computeOnClient(client -> SurveyMap.size()));
	}

	static void test(ClientGameTestContext context, TestSingleplayerContext world) {
		context.waitTicks(80);
		check(on(world, server -> player(server).getInventory().contains(stack -> stack.is(ModBlocks.CYBER_MAP))), "no map after joining");
		check(context.computeOnClient(client -> MapScanner.size()) > 40, "the map did not scan the land");

		context.runOnClient(client -> client.setScreen(new MapScreen()));
		context.waitTicks(20);
		context.takeScreenshot("map_big");
		context.runOnClient(client -> client.setScreen(null));

		// Wristband without a map does nothing, with a blueprint it does.
		run(world, server -> {
			ServerPlayer player = player(server);
			player.getInventory().clearContent();
			MapGear.setWrist(player, new ItemStack(ModBlocks.WRISTBAND));
			check(MapGear.access(player) == MapGear.Access.NONE, "an empty wristband shows a map");
			check(MapGear.link(player), "the blueprint does not fit the wristband");
			check(!MapGear.link(player), "the wristband took a second blueprint");
			check(MapGear.access(player) == MapGear.Access.ACTIVE, "the linked wristband shows no map");
		});
		context.waitTicks(20);
		check(context.computeOnClient(client -> MapGear.access(client.player)) == MapGear.Access.ACTIVE, "the client does not know about the wristband");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(20);
		context.takeScreenshot("map_wristband");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		run(world, server -> {
			MapGear.unequip(player(server));
			check(player(server).getInventory().contains(MapGear::isLinked), "the wristband lost its map when it was taken off");
			player(server).getInventory().clearContent();
		});

		// Vehicle.
		int id = on(world, server -> {
			ServerPlayer player = player(server);
			Entity horse = EntityType.HORSE.spawn(player.level(), player.blockPosition().east(3), EntitySpawnReason.COMMAND);
			player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(ModBlocks.MAP_BLUEPRINT));
			UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, horse, null);
			check(MapGear.hasMap(horse), "the blueprint does not fit the vehicle");
			player.getInventory().clearContent();
			check(MapGear.access(player) == MapGear.Access.NONE, "map without a vehicle");
			player.startRiding(horse, true, false);
			return horse.getId();
		});
		context.waitTicks(20);
		check(context.computeOnClient(client -> MapGear.access(client.player)) == MapGear.Access.ACTIVE, "no map on the vehicle's screen");
		context.takeScreenshot("map_vehicle");
		run(world, server -> {
			player(server).stopRiding();
			player(server).level().getEntity(id).discard();
		});
		context.waitTicks(5);
		run(world, server -> {
			ServerPlayer player = player(server);
			check(!player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12), item -> item.getItem().is(ModBlocks.MAP_BLUEPRINT)).isEmpty()
					|| player.getInventory().contains(stack -> stack.is(ModBlocks.MAP_BLUEPRINT)), "the vehicle did not give the blueprint back");
			player.getInventory().clearContent();
		});
	}
}
