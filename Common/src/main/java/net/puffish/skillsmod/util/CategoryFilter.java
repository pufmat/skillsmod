package net.puffish.skillsmod.util;

import net.minecraft.util.StringRepresentable;

public enum CategoryFilter implements StringRepresentable {
	ALL("all"),
	WITH_EXPERIENCE("with_experience"),
	WITH_LEVEL("with_level");

	public static final StringRepresentable.EnumCodec<CategoryFilter> CODEC = StringRepresentable.fromEnum(CategoryFilter::values);

	private final String name;

	CategoryFilter(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
