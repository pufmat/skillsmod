package net.puffish.skillsmod.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.SerializableArgument.ContextFree;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Skill;

import java.util.concurrent.CompletableFuture;

public class SkillArgument implements ContextFree<String> {

	public static final MapCodec<SkillArgument> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			Codec.STRING.fieldOf("category_argument_name").forGetter(SkillArgument::getCategoryArgumentName)
	).apply(instance, SkillArgument::new));

	public static final StreamCodec<ByteBuf, SkillArgument> STREAM_CODEC = ByteBufCodecs.STRING_UTF8
			.map(SkillArgument::new, SkillArgument::getCategoryArgumentName);

	public static final Type<SkillArgument> TYPE = new Type<>(MAP_CODEC, STREAM_CODEC);

	private static final DynamicCommandExceptionType NO_SUCH_SKILL = new DynamicCommandExceptionType(
			id -> SkillsMod.createTranslatable("command", "no_such_skill", id)
	);

	private final String categoryArgumentName;

	private SkillArgument(String categoryArgumentName) {
		this.categoryArgumentName = categoryArgumentName;
	}

	public String getCategoryArgumentName() {
		return categoryArgumentName;
	}

	public static ArgumentType<String> skillFromCategory(String categoryArgumentName) {
		return new SkillArgument(categoryArgumentName).toBrigadier();
	}

	public static Skill getSkillFromCategory(CommandContext<CommandSourceStack> context, String name, Category category) throws CommandSyntaxException {
		var skillId = context.getArgument(name, String.class);
		return category.getSkill(skillId).orElseThrow(() -> NO_SUCH_SKILL.create(skillId));
	}

	@Override
	public String parse(StringReader reader) throws CommandSyntaxException {
		return reader.readString();
	}

	@Override
	public Type<SkillArgument> type() {
		return TYPE;
	}

	@Override
	public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
		var categoryId = SkillsMod.convertIdentifier(context.getArgument(categoryArgumentName, Identifier.class));
		SkillsMod.getInstance()
				.getSkills(categoryId)
				.ifPresent(skills -> SuggestionContext.suggest(skills, builder));
		return builder.buildFuture();
	}
}