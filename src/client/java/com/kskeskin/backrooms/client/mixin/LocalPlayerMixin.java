package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.player.LocalPlayer;

import com.kskeskin.backrooms.client.Stamina;

/** Out of stamina: no sprinting until it has come back above 30 %. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
	private void backrooms$outOfBreath(CallbackInfoReturnable<Boolean> cir) {
		if (Stamina.blocked()) cir.setReturnValue(false);
	}

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void backrooms$stopSprinting(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (Stamina.blocked() && self.isSprinting()) self.setSprinting(false);
	}
}
