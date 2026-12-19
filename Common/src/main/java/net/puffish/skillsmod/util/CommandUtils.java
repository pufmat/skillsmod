package net.puffish.skillsmod.util;

import com.google.common.collect.ObjectArrays;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.puffish.skillsmod.SkillsMod;

import java.util.Collection;

public class CommandUtils {

	public static void sendSuccess(CommandContext<CommandSourceStack> context, ServerPlayer player, String command, Object... args) {
		context.getSource().sendSuccess(() -> SkillsMod.createTranslatable(
				"command", command + ".success", ObjectArrays.concat(args, player.getDisplayName())
		), true);
	}

	public static void sendSuccess(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players, String command, Object... args) {
		if (players.size() == 1) {
			context.getSource().sendSuccess(() -> SkillsMod.createTranslatable(
					"command", command + ".success.single", ObjectArrays.concat(args, players.iterator().next().getDisplayName())
			), true);
		} else {
			context.getSource().sendSuccess(() -> SkillsMod.createTranslatable(
					"command", command + ".success.multiple", ObjectArrays.concat(args, players.size())
			), true);
		}
	}

}
