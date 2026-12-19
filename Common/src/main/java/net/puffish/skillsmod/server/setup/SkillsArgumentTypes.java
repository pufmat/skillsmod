package net.puffish.skillsmod.server.setup;

import net.minecraft.core.registries.BuiltInRegistries;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.commands.arguments.CategoryArgument;
import net.puffish.skillsmod.commands.arguments.SkillArgument;

public class SkillsArgumentTypes {
	public static void register(ServerRegistrar registrar) {
		registrar.register(
				BuiltInRegistries.COMMAND_ARGUMENT_TYPE,
				SkillsMod.createIdentifier("category"),
				CategoryArgument.TYPE
		);
		registrar.register(
				BuiltInRegistries.COMMAND_ARGUMENT_TYPE,
				SkillsMod.createIdentifier("skill"),
				SkillArgument.TYPE
		);
	}
}
