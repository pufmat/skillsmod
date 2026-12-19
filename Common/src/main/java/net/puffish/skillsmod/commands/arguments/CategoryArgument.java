package net.puffish.skillsmod.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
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
import net.puffish.skillsmod.api.SkillsAPI;
import net.puffish.skillsmod.util.CategoryFilter;

import java.util.concurrent.CompletableFuture;

public class CategoryArgument implements ContextFree<Identifier> {

	public static final MapCodec<CategoryArgument> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			CategoryFilter.CODEC.fieldOf("filter").forGetter(CategoryArgument::getFilter)
	).apply(instance, CategoryArgument::new));

	public static final StreamCodec<ByteBuf, CategoryArgument> STREAM_CODEC = ByteBufCodecs.enumCodec(CategoryFilter.class, CategoryFilter::ordinal)
			.map(CategoryArgument::new, CategoryArgument::getFilter);

	public static final Type<CategoryArgument> TYPE = new Type<>(MAP_CODEC, STREAM_CODEC);

	private static final DynamicCommandExceptionType NO_SUCH_CATEGORY = new DynamicCommandExceptionType(
			id -> SkillsMod.createTranslatable("command", "no_such_category", id)
	);

	private static final DynamicCommandExceptionType NO_EXPERIENCE = new DynamicCommandExceptionType(
			id -> SkillsMod.createTranslatable("command", "no_experience", id)
	);

	private static final DynamicCommandExceptionType NO_LEVEL = new DynamicCommandExceptionType(
			id -> SkillsMod.createTranslatable("command", "no_level", id)
	);

	private final CategoryFilter filter;

	private CategoryArgument(CategoryFilter filter) {
		this.filter = filter;
	}

	public CategoryFilter getFilter() {
		return filter;
	}

	public static ArgumentType<Identifier> category() {
		return new CategoryArgument(CategoryFilter.ALL).toBrigadier();
	}

	public static ArgumentType<Identifier> categoryOnlyWithExperience() {
		return new CategoryArgument(CategoryFilter.WITH_EXPERIENCE).toBrigadier();
	}

	public static ArgumentType<Identifier> categoryOnlyWithLevel() {
		return new CategoryArgument(CategoryFilter.WITH_LEVEL).toBrigadier();
	}

	public static Category getCategory(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
		var categoryId = SkillsMod.convertIdentifier(context.getArgument(name, Identifier.class));
		return SkillsAPI.getCategory(categoryId)
				.orElseThrow(() -> NO_SUCH_CATEGORY.create(categoryId));
	}

	public static Category getCategoryOnlyWithExperience(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
		var categoryId = SkillsMod.convertIdentifier(context.getArgument(name, Identifier.class));
		var category = SkillsAPI.getCategory(categoryId)
				.orElseThrow(() -> NO_SUCH_CATEGORY.create(categoryId));
		if (category.getExperience().isEmpty()) {
			throw NO_EXPERIENCE.create(categoryId);
		}
		return category;
	}

	public static Category getCategoryOnlyWithLevel(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
		var categoryId = SkillsMod.convertIdentifier(context.getArgument(name, Identifier.class));
		var category = SkillsAPI.getCategory(categoryId)
				.orElseThrow(() -> NO_SUCH_CATEGORY.create(categoryId));
		if (category.getExperience().isEmpty() && category.getExchange().isEmpty()) {
			throw NO_LEVEL.create(categoryId);
		}
		return category;
	}

	@Override
	public Identifier parse(StringReader reader) throws CommandSyntaxException {
		return Identifier.read(reader);
	}

	@Override
	public Type<CategoryArgument> type() {
		return TYPE;
	}

	@Override
	public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
		return SuggestionContext.suggestResource(SkillsMod.getInstance().getCategories(filter).stream(), builder);
	}
}