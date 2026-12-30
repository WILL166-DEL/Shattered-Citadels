package dev.shatteredcitadels.boss;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.config.CitadelConfig;

/**
 * The one place where bosses change blocks. Outer ruins break; anything in {@code #shatteredcitadels:protected_core}, anything
 * with a block entity (chests, seals, spawners) and anything unbreakable never does.
 */
public final class Destruction {
	public static final TagKey<Block> PROTECTED = TagKey.create(Registries.BLOCK, ShatteredCitadels.id("protected_core"));

	/** Lowest usual height of the End island's surface, used when there is no arena. */
	private static final int END_SURFACE = 58;

	private static long budgetTick = -1;
	private static int spent;

	private Destruction() {
	}

	/** @param home middle of the arena, or null for the End island */
	public static boolean canChange(ServerLevel level, BlockPos pos, @Nullable BlockPos home) {
		CitadelConfig.Destruction rules = CitadelConfig.get().destruction;

		if (!rules.enabled || rules.respectMobGriefing && !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return false;
		}

		// The seal stands one block above the floor.
		if (pos.getY() < (home == null ? END_SURFACE : home.getY() - 1) - rules.maxDepth) {
			return false;
		}

		if (rules.onlyInsideArena && home != null
				&& Mth.square(pos.getX() - home.getX()) + Mth.square(pos.getZ() - home.getZ()) > Mth.square(rules.arenaRadius)) {
			return false;
		}

		BlockState state = level.getBlockState(pos);
		float hardness = state.getDestroySpeed(level, pos);
		return !state.is(PROTECTED) && !state.hasBlockEntity() && hardness >= 0 && hardness <= rules.maxHardness;
	}

	public static boolean breakBlock(ServerLevel level, BlockPos pos, @Nullable BlockPos home) {
		BlockState state = level.getBlockState(pos);

		if (state.isAir() || !state.getFluidState().isEmpty() || !canChange(level, pos, home)) {
			return false;
		}

		if (level.getGameTime() != budgetTick) {
			budgetTick = level.getGameTime();
			spent = 0;
		}

		if (++spent > CitadelConfig.get().destruction.maxBlocksPerTick) {
			return false;
		}

		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

		if (level.getRandom().nextFloat() < CitadelConfig.get().destruction.debrisChance && state.isCollisionShapeFullBlock(level, pos)) {
			throwDebris(level, pos, state);
		}

		return true;
	}

	/** Debris is only for show: it does not land as a block and drops nothing, so craters stay open. */
	private static void throwDebris(ServerLevel level, BlockPos pos, BlockState state) {
		FallingBlockEntity debris = FallingBlockEntity.fall(level, pos, state);
		debris.disableDrop();
		debris.dropItem = false;
		var random = level.getRandom();
		debris.setDeltaMovement((random.nextDouble() - 0.5) * 0.5, 0.35 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.5);
		debris.hurtMarked = true;
	}

	/** A bowl-shaped hole. */
	public static void crater(ServerLevel level, Vec3 centre, double radius, @Nullable BlockPos home) {
		int reach = Mth.ceil(radius);
		BlockPos middle = BlockPos.containing(centre);

		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach))) {
			double distance = Math.sqrt(pos.distToCenterSqr(centre));

			if (distance <= radius - level.getRandom().nextDouble() * 0.9) {
				breakBlock(level, pos.immutable(), home);
			}
		}
	}

	/** Puts a block on the ground if it is allowed to change there, for example fire or magma. */
	public static void scar(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockPos home, boolean intoAir) {
		if (CitadelConfig.get().destruction.leaveFireAndMagma && level.getBlockState(pos).isAir() == intoAir && canChange(level, pos, home)
				&& state.canSurvive(level, pos)) {
			level.setBlock(pos, state, Block.UPDATE_ALL);
		}
	}
}
