package com.vucelich.playertrades.fabric;

import com.vucelich.playertrades.perm.PermissionChecker;

import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TradeCommands {
	private TradeCommands() {}

	public static void register(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("trade")
				.executes(context -> withPlayer(context.getSource(), (runtime, player) -> runtime.reopen(player)))
				.then(Commands.literal("offer")
						.executes(context -> withPlayer(context.getSource(), (runtime, player) -> runtime.postOffer(player, "")))
						.then(Commands.argument("text", StringArgument.greedyString())
								.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
										runtime.postOffer(player, StringArgument.getString(context, "text"))))))
				.then(Commands.literal("accept")
						.then(Commands.argument("player", StringArgument.string())
								.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
										runtime.accept(player, StringArgument.getString(context, "player"))))))
				.then(Commands.literal("cancel")
						.executes(context -> withPlayer(context.getSource(), (runtime, player) -> runtime.cancel(player))))
				.then(Commands.literal("log")
						.requires(allowed(PermissionChecker.ADMIN_LOG))
						.executes(context -> withPlayer(context.getSource(), (runtime, player) -> say(player, runtime.logPage(null, 1))))
						.then(Commands.literal("show")
								.then(Commands.argument("id", StringArgument.string())
										.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
												say(player, runtime.logShow(StringArgument.getString(context, "id")))))))
						.then(Commands.argument("selector", StringArgument.string())
								.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
										say(player, page(runtime, StringArgument.getString(context, "selector"), 1))))
								.then(Commands.argument("page", IntegerArgument.integer(1))
										.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
												say(player, page(runtime, StringArgument.getString(context, "selector"), IntegerArgument.getInteger(context, "page"))))))))
				.then(Commands.literal("admin")
						.then(Commands.literal("cancel")
								.requires(allowed(PermissionChecker.ADMIN_CANCEL))
								.then(Commands.argument("player", StringArgument.string())
										.executes(context -> withPlayer(context.getSource(), (runtime, player) ->
												runtime.adminCancel(player, StringArgument.getString(context, "player"))))))
						.then(Commands.literal("reload")
								.requires(allowed(PermissionChecker.ADMIN_RELOAD))
								.executes(context -> withPlayer(context.getSource(), (runtime, player) -> {
									runtimeTell(player, runtime.reload());
									return 1;
								})))));
	}

	/**
	 * Minecraft 26.4 only accepts its own permission checks in {@code requires}, so the custom node check goes through
	 * Fabric API's permission predicate. The {@code false} fallback hides the command wherever the check cannot run.
	 */
	private static java.util.function.Predicate<net.minecraft.commands.CommandSourceStack> allowed(String node) {
		return PermissionPredicates.custom(context -> {
			TradeRuntime runtime = TradeEvents.runtime();
			return runtime != null
					&& context.orElse(PermissionContext.ENTITY, null) instanceof ServerPlayer player
					&& runtime.permits(player, node);
		}, false);
	}

	private static java.util.List<String> page(TradeRuntime runtime, String selector, int explicitPage) {
		if (selector.chars().allMatch(Character::isDigit)) {
			return runtime.logPage(null, Integer.parseInt(selector));
		}
		return runtime.logPage(selector, explicitPage);
	}

	private static int say(ServerPlayer player, java.util.List<String> lines) {
		for (String line : lines) {
			player.sendSystemMessage(Component.literal(line));
		}
		return 1;
	}

	private static void runtimeTell(ServerPlayer player, String message) {
		player.sendSystemMessage(Component.literal(message));
	}

	private static int withPlayer(net.minecraft.commands.CommandSourceStack source, TradeCommand command) {
		ServerPlayer player = source.getPlayer();
		TradeRuntime runtime = TradeEvents.runtime();
		if (player == null || runtime == null) {
			source.sendFailure(Component.literal("Only a player on a running server can do that."));
			return 0;
		}
		return command.run(runtime, player);
	}

	@FunctionalInterface
	private interface TradeCommand {
		int run(TradeRuntime runtime, ServerPlayer player);
	}
}
