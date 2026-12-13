package com.kskeskin.backrooms.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.server.level.ServerLevel;

import com.kskeskin.backrooms.event.Backrooms;

/** Level 2 (the city) stays exactly as built: no random ticks (saplings, leaves, grass, snow, copper ...). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@ModifyVariable(method = "tickChunk", at = @At("HEAD"), argsOnly = true)
	private int backrooms$noRandomTicksInLevel2(int randomTickSpeed) {
		return ((ServerLevel) (Object) this).dimension() == Backrooms.LEVEL_2 || ((ServerLevel) (Object) this).dimension() == Backrooms.LEVEL_4 || ((ServerLevel) (Object) this).dimension() == Backrooms.LEVEL_5 ? 0 : randomTickSpeed;
	}
}
