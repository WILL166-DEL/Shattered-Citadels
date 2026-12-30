package dev.shatteredcitadels.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.Destruction;
import dev.shatteredcitadels.boss.Move;
import dev.shatteredcitadels.boss.MoveSets;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.progress.EndPortalRitual;
import dev.shatteredcitadels.progress.KillTracker;
import dev.shatteredcitadels.registry.ModBlocks;

/** Rules that can be checked on a server without a player. */
public final class RulesGameTest {
	@GameTest
	public void everyCitadelIsRegisteredWithAllPieces(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();

		for (BossKind kind : BossKind.values()) {
			check(helper, level.registryAccess().lookupOrThrow(Registries.STRUCTURE).containsKey(ShatteredCitadels.id(kind.id())), "no structure for " + kind);

			for (String piece : new String[] {"nw", "ne", "sw", "se"}) {
				check(helper, level.getStructureManager().get(ShatteredCitadels.id(kind.id() + "/" + piece)).isPresent(), kind + " has no piece " + piece);
			}
		}

		helper.succeed();
	}

	@GameTest
	public void everyBossHasMovesForEveryPhase(GameTestHelper helper) {
		for (BossKind kind : BossKind.values()) {
			check(helper, MoveSets.of(kind).stream().filter(move -> move.minPhase() == 1).count() >= 2, kind + " would stand still in phase 1");

			for (Move move : MoveSets.of(kind)) {
				check(helper, move.windup() >= 10 && move.duration() > move.windup(), move.id() + " gives no warning");
			}
		}

		helper.succeed();
	}

	@GameTest
	public void gateNeedsAllFourBosses(GameTestHelper helper) {
		KillTracker tracker = new KillTracker();
		tracker.setKill("a", BossKind.BASTION_COLOSSUS, true);
		tracker.setKill("a", BossKind.CALDERA_FORGEMASTER, true);
		tracker.setKill("a", BossKind.STORM_HERALD, true);
		tracker.setKill("a", BossKind.WORLD_SHATTERER, true);
		check(helper, !EndGate.requirementsMet(tracker.progress("a")), "three bosses and the optional one opened the gate");
		tracker.setKill("a", BossKind.ABYSSAL_MONOLITH, true);
		check(helper, EndGate.requirementsMet(tracker.progress("a")), "four bosses did not open the gate");
		check(helper, !EndGate.requirementsMet(tracker.progress("b")), "another team got in for free");
		tracker.setKill("a", BossKind.STORM_HERALD, false);
		check(helper, !EndGate.requirementsMet(tracker.progress("a")), "taking a kill back did not close the gate");
		helper.succeed();
	}

	@GameTest
	public void craterSparesTheProtectedCore(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos middle = helper.absolutePos(new BlockPos(4, 4, 4));

		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2))) {
			level.setBlock(pos.immutable(), (pos.getX() == middle.getX() ? ModBlocks.WARDED_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		Destruction.crater(level, Vec3.atCenterOf(middle), 2.9, middle);
		check(helper, level.getBlockState(middle).is(ModBlocks.WARDED_BRICKS), "the protected core broke");
		check(helper, level.getBlockState(middle.east()).isAir(), "the outer ruins did not break");

		level.setBlock(middle.east(), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
		CitadelConfig.get().destruction.enabled = false;
		Destruction.crater(level, Vec3.atCenterOf(middle), 2.9, middle);
		CitadelConfig.get().destruction.enabled = true;
		check(helper, level.getBlockState(middle.east()).is(Blocks.STONE_BRICKS), "blocks broke although destruction is off");
		helper.succeed();
	}

	/** High in the air there is no ground to build on, so the portal has to bring its own. */
	@GameTest
	public void portalOverNothingGetsAPlatform(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos death = helper.absolutePos(new BlockPos(4, 80, 4));
		BlockPos portal = EndPortalRitual.place(level, death);
		check(helper, portal.getX() == death.getX() && portal.getZ() == death.getZ(), "the portal is not where the boss died");
		check(helper, death.getY() - portal.getY() <= 1, "the portal is " + (death.getY() - portal.getY()) + " blocks below");
		check(helper, level.getBlockState(portal).is(Blocks.END_PORTAL), "there is no portal");
		check(helper, level.getBlockState(portal.north(2)).is(Blocks.END_PORTAL_FRAME), "there is no frame");
		check(helper, level.getBlockState(portal.north(4)).is(ModBlocks.WARDED_BRICKS), "there is no platform");
		helper.succeed();
	}

	@GameTest
	public void portalOverLavaIsSafe(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos lava = helper.absolutePos(new BlockPos(4, 120, 4));

		for (BlockPos pos : BlockPos.betweenClosed(lava.offset(-7, 0, -7), lava.offset(7, 0, 7))) {
			level.setBlock(pos.immutable(), Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		BlockPos portal = EndPortalRitual.place(level, lava.above(6));
		check(helper, portal.equals(lava), "built at " + portal + " instead of on the lava at " + lava);

		for (BlockPos pos : BlockPos.betweenClosed(lava.offset(-3, 0, -3), lava.offset(3, 0, 3))) {
			check(helper, level.getFluidState(pos).isEmpty(), "lava next to the portal at " + pos);
		}

		for (BlockPos pos : BlockPos.betweenClosed(lava.offset(-9, -1, -9), lava.offset(9, 4, 9))) {
			level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		helper.succeed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}
}
