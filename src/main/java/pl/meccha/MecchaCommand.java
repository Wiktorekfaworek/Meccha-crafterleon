package pl.meccha;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;

/** /meccha start [przygotowanie] [szukanie] [szukajacy], /meccha stop */
public final class MecchaCommand {
	private static final int PREP = 90;
	private static final int SEEK = 240;

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("meccha")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start")
						.executes(c -> Game.start(c.getSource(), PREP, SEEK, null))
						.then(Commands.argument("przygotowanie", IntegerArgumentType.integer(5, 600))
								.then(Commands.argument("szukanie", IntegerArgumentType.integer(10, 3600))
										.executes(c -> Game.start(c.getSource(),
												IntegerArgumentType.getInteger(c, "przygotowanie"),
												IntegerArgumentType.getInteger(c, "szukanie"), null))
										.then(Commands.argument("szukajacy", EntityArgument.player())
												.executes(c -> Game.start(c.getSource(),
														IntegerArgumentType.getInteger(c, "przygotowanie"),
														IntegerArgumentType.getInteger(c, "szukanie"),
														EntityArgument.getPlayer(c, "szukajacy")))))))
				.then(Commands.literal("stop")
						.executes(c -> {
							Game.stop(c.getSource().getServer());
							return 1;
						})));
	}
}
