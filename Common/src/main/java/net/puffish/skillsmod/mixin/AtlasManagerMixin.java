package net.puffish.skillsmod.mixin;

import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.puffish.skillsmod.client.config.ClientBackgroundConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AtlasManager.class)
public class AtlasManagerMixin {

	@Inject(method = "tick", at = @At("HEAD"))
	private void injectAtTick(CallbackInfo ci) {
		ClientBackgroundConfig.tick();
	}

}
