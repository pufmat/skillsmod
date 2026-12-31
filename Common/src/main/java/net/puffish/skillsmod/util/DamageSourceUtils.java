package net.puffish.skillsmod.util;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.puffish.skillsmod.access.DamageSourceAccess;

import java.util.Optional;

public final class DamageSourceUtils {

	public static Optional<ItemStack> getWeapon(DamageSource source) {
		if (source == null) {
			return Optional.empty();
		}
		if (source instanceof DamageSourceAccess access) {
			var weapon = access.puffish_skills$getWeapon();
			if (weapon != null && weapon.isPresent()) {
				return weapon;
			}
		}
		var weapon = source.getWeaponItem();
		if (weapon != null && !weapon.isEmpty()) {
			return Optional.of(weapon);
		}
		if (source.getEntity() instanceof LivingEntity livingEntity) {
			return Optional.ofNullable(livingEntity.getMainHandItem());
		}
		return Optional.empty();
	}

}
