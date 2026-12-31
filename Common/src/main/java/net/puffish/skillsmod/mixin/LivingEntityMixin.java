package net.puffish.skillsmod.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.puffish.skillsmod.access.LivingEntityAccess;
import net.puffish.skillsmod.access.LevelChunkAccess;
import net.puffish.skillsmod.api.SkillsAPI;
import net.puffish.skillsmod.experience.source.builtin.HealExperienceSource;
import net.puffish.skillsmod.experience.source.builtin.KillEntityExperienceSource;
import net.puffish.skillsmod.experience.source.builtin.SharedKillEntityExperienceSource;
import net.puffish.skillsmod.experience.source.builtin.util.AntiFarmingPerEntity;
import net.puffish.skillsmod.util.AttackerInfo;
import net.puffish.skillsmod.util.DamageSourceUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin implements LivingEntityAccess {

	@Unique
	private int entityDroppedXp = 0;

	@Unique
	private final Map<ServerPlayer, Float> damageShare = new WeakHashMap<>();

	@Unique
	private final AntiFarmingPerEntity.State antiFarmingPerEntityState = new AntiFarmingPerEntity.State();

	@Inject(method = "heal", at = @At("TAIL"))
	private void injectAtHeal(float amount, CallbackInfo ci) {
		if (amount > 0) {
			if (((LivingEntity) (Object) this) instanceof ServerPlayer player) {
				SkillsAPI.updateExperienceSources(
						player,
						HealExperienceSource.class,
						es -> (int) Math.round(es.calculation().evaluate(
								new HealExperienceSource.Data(player, amount)
						))
				);
			}
		}
	}

	@Inject(method = "dropAllDeathLoot", at = @At("TAIL"))
	private void injectAtDropAllDeathLoot(ServerLevel world, DamageSource source, CallbackInfo ci) {
		AttackerInfo.detect(source.getEntity(), attackerInfo -> {
			var entity = ((LivingEntity) (Object) this);
			var weapon = DamageSourceUtils.getWeapon(source).orElse(ItemStack.EMPTY);
			var player = attackerInfo.player();

			var antiFarmingPerChunkState = entity.level()
					.getChunkAt(entity.blockPosition()) instanceof LevelChunkAccess chunkAccess
					? chunkAccess.puffish_skills$getAntiFarmingPerChunkState()
					: null;
			if (antiFarmingPerChunkState != null) {
				antiFarmingPerChunkState.removeOutdated();
			}

			SkillsAPI.updateExperienceSources(
					player,
					KillEntityExperienceSource.class,
					es -> {
						if (attackerInfo.matchesTamedActivity(es.tamedActivity())
								&& (antiFarmingPerChunkState == null
										|| es.antiFarmingPerChunk()
										.map(antiFarmingPerChunkState::tryIncrement)
										.orElse(true))
						) {
							return (int) Math.round(es.calculation().evaluate(
									new KillEntityExperienceSource.Data(
											player,
											entity,
											weapon,
											source,
											entityDroppedXp
									)
							));
						}
						return 0;
					}
			);

			var entries = damageShare.entrySet();
			var totalDamage = entries.stream().mapToDouble(Map.Entry::getValue).sum();
			for (var entry : entries) {
				SkillsAPI.updateExperienceSources(
						entry.getKey(),
						SharedKillEntityExperienceSource.class,
						es -> {
							if (attackerInfo.matchesTamedActivity(es.tamedActivity())
									&& (antiFarmingPerChunkState == null
											|| es.antiFarmingPerChunk()
											.map(antiFarmingPerChunkState::tryIncrement)
											.orElse(true))
							) {
								return (int) Math.round(es.calculation().evaluate(
										new SharedKillEntityExperienceSource.Data(
												entry.getKey(),
												entity,
												weapon,
												source,
												entityDroppedXp,
												totalDamage,
												entries.size(),
												entry.getValue() / totalDamage
										)
								));
							}
							return 0;
						}
				);
			}
		});
	}

	@ModifyArg(
			method = "dropExperience",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"
			),
			index = 2
	)
	private int modifyArgAtAward(int droppedXp) {
		entityDroppedXp = droppedXp;
		return droppedXp;
	}

	@Override
	public Map<ServerPlayer, Float> puffish_skills$getDamageShare() {
		return damageShare;
	}

	@Override
	public AntiFarmingPerEntity.State puffish_skills$getAntiFarmingPerEntityState() {
		return antiFarmingPerEntityState;
	}
}
