package com.kskeskin.backrooms.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

import com.kskeskin.backrooms.event.Backrooms;

/** The concrete powder and gravel the city is built from must not fall down in Level 2. */
@Mixin(FallingBlock.class)
public abstract class FallingBlockMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void backrooms$staysInLevel2(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if ((level.dimension() == Backrooms.LEVEL_2 || level.dimension() == Backrooms.LEVEL_4 || level.dimension() == Backrooms.LEVEL_5)) ci.cancel();
	}
}
