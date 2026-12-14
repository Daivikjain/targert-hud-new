package com.targethud.mixin;

import com.targethud.TargetHudClient;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityTotemMixin {
	private static final byte TOTEM_USED_STATUS = 35;

	@Inject(method = "handleEntityEvent", at = @At("HEAD"))
	private void targethud$onEntityEvent(byte status, CallbackInfo ci) {
		if (status == TOTEM_USED_STATUS && (Object) this instanceof Player player) {
			TargetHudClient.onTotemUsed(player);
		}
	}
}
