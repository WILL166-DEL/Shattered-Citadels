package dev.shatteredcitadels.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import dev.shatteredcitadels.boss.BossKind;
import dev.shatteredcitadels.boss.CitadelBoss;
import dev.shatteredcitadels.config.CitadelConfig;
import dev.shatteredcitadels.dragon.AwakenedDragon;
import dev.shatteredcitadels.dragon.DragonReplacer;
import dev.shatteredcitadels.progress.EndGate;
import dev.shatteredcitadels.progress.EndPortalRitual;
import dev.shatteredcitadels.progress.KillTracker;

/** {@code /citadels status} is for everyone, the rest is for operators (or single player with cheats). */
public final class CitadelsCommand {
	private static final String DRAGON = "awakened_dragon";

	private CitadelsCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
			var setKill = Commands.literal("setkill").requires(CitadelsCommand::isOperator);
			var summon = Commands.literal("summon").requires(CitadelsCommand::isOperator);

			for (BossKind kind : BossKind.values()) {
				setKill.then(Commands.literal(kind.id()).then(Commands.argument("killed", BoolArgumentType.bool()).executes(context -> setKill(context, kind))));
				summon.then(Commands.literal(kind.id()).executes(context -> summon(context, kind)));
			}

			setKill.then(Commands.literal(DRAGON).then(Commands.argument("killed", BoolArgumentType.bool()).executes(CitadelsCommand::setDragon)));
			summon.then(Commands.literal(DRAGON).executes(CitadelsCommand::summonDragon));

			dispatcher.register(Commands.literal("citadels")
					.then(Commands.literal("status").executes(CitadelsCommand::status))
					.then(setKill)
					.then(summon)
					.then(Commands.literal("spawn_portal_here").requires(CitadelsCommand::isOperator).executes(CitadelsCommand::spawnPortal))
					.then(Commands.literal("defeat_dragon").requires(CitadelsCommand::isOperator).executes(CitadelsCommand::defeatDragon))
					.then(Commands.literal("reset").requires(CitadelsCommand::isOperator).executes(CitadelsCommand::reset))
					.then(Commands.literal("reload").requires(CitadelsCommand::isOperator).executes(CitadelsCommand::reload)));
		});
	}

	private static boolean isOperator(CommandSourceStack source) {
		return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private static String group(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		return player == null ? EndGate.WORLD : EndGate.groupOf(player);
	}

	private static int status(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		MinecraftServer server = source.getServer();
		String group = group(source);
		KillTracker.Progress progress = KillTracker.get(server).progress(group);
		int done = Math.min(EndGate.countedKills(progress), EndGate.neededKills());
		source.sendSuccess(() -> Component.translatable("commands.shatteredcitadels.status", group, done, EndGate.neededKills()).withStyle(ChatFormatting.GOLD), false);

		for (BossKind kind : BossKind.values()) {
			if (kind == BossKind.WORLD_SHATTERER && !CitadelConfig.get().gate.extraBossEnabled) {
				continue;
			}

			boolean required = EndGate.required().contains(kind);
			source.sendSuccess(() -> line(kind.displayName(), progress.has(kind)).append(required ? Component.empty()
					: Component.translatable("commands.shatteredcitadels.optional").withStyle(ChatFormatting.GRAY)), false);
		}

		source.sendSuccess(() -> line(Component.translatable("commands.shatteredcitadels.gate"), EndGate.isOpen(server, group)), false);
		source.sendSuccess(() -> line(Component.translatable("entity.shatteredcitadels.awakened_dragon"), progress.dragonSlain()), false);
		return done;
	}

	private static MutableComponent line(Component name, boolean done) {
		return Component.literal(done ? " [x] " : " [ ] ").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.RED).append(name.copy().withStyle(ChatFormatting.WHITE));
	}

	private static int setKill(CommandContext<CommandSourceStack> context, BossKind kind) {
		boolean killed = BoolArgumentType.getBool(context, "killed");
		KillTracker.get(context.getSource().getServer()).setKill(group(context.getSource()), kind, killed);
		return status(context);
	}

	private static int setDragon(CommandContext<CommandSourceStack> context) {
		KillTracker.get(context.getSource().getServer()).setDragonSlain(group(context.getSource()), BoolArgumentType.getBool(context, "killed"));
		return status(context);
	}

	private static int summon(CommandContext<CommandSourceStack> context, BossKind kind) {
		CommandSourceStack source = context.getSource();

		if (source.getLevel().getDifficulty() == Difficulty.PEACEFUL) {
			source.sendFailure(Component.translatable("message.shatteredcitadels.peaceful"));
			return 0;
		}

		double yaw = Math.toRadians(source.getRotation().y);
		Vec3 at = source.getPosition().add(-Math.sin(yaw) * 10, kind.flying ? 3 : 0, Math.cos(yaw) * 10);
		CitadelBoss boss = CitadelBoss.summon(source.getLevel(), kind, at, null);

		if (boss == null) {
			return 0;
		}

		source.sendSuccess(() -> Component.translatable("commands.shatteredcitadels.summoned", kind.displayName()), true);
		return 1;
	}

	private static int summonDragon(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getLevel();

		if (level.dimension() != Level.END) {
			source.sendFailure(Component.translatable("commands.shatteredcitadels.only_in_end"));
			return 0;
		}

		EnderDragon old = level.getDragons().stream().findFirst().orElse(null);

		if (old instanceof AwakenedDragon || DragonReplacer.spawn(level, old) == null) {
			source.sendFailure(Component.translatable("commands.shatteredcitadels.dragon_exists"));
			return 0;
		}

		source.sendSuccess(() -> Component.translatable("commands.shatteredcitadels.summoned", Component.translatable("entity.shatteredcitadels.awakened_dragon")), true);
		return 1;
	}

	private static int defeatDragon(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel end = source.getServer().getLevel(Level.END);

		if (end != null) {
			for (EnderDragon dragon : end.getDragons()) {
				if (dragon instanceof AwakenedDragon awakened) {
					awakened.startDying();
					source.sendSuccess(() -> Component.translatable("commands.shatteredcitadels.dragon_dying"), true);
					return 1;
				}
			}
		}

		source.sendFailure(Component.translatable("commands.shatteredcitadels.no_dragon"));
		return 0;
	}

	/** Opens the gate as well, so the portal works no matter how many bosses are dead. */
	private static int spawnPortal(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();

		if (source.getLevel().dimension() == Level.END) {
			source.sendFailure(Component.translatable("message.shatteredcitadels.portal_in_end"));
			return 0;
		}

		double yaw = Math.toRadians(source.getRotation().y);
		int ahead = source.getPlayer() == null ? 0 : CitadelConfig.get().portal.safetyRadius + 2;
		KillTracker.get(source.getServer()).openGate(group(source));
		BlockPos portal = EndPortalRitual.place(source.getLevel(), BlockPos.containing(source.getPosition().add(-Math.sin(yaw) * ahead, 0, Math.cos(yaw) * ahead)));
		source.sendSuccess(() -> Component.translatable("message.shatteredcitadels.portal_open", portal.getX(), portal.getY(), portal.getZ()), true);
		return 1;
	}

	private static int reset(CommandContext<CommandSourceStack> context) {
		KillTracker.get(context.getSource().getServer()).reset();
		return status(context) + 1;
	}

	private static int reload(CommandContext<CommandSourceStack> context) {
		if (!CitadelConfig.load()) {
			context.getSource().sendFailure(Component.translatable("commands.shatteredcitadels.config_error"));
			return 0;
		}

		context.getSource().sendSuccess(() -> Component.translatable("commands.shatteredcitadels.reloaded"), true);
		return 1;
	}
}
