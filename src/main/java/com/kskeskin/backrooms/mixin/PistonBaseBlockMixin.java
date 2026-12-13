package com.kskeskin.backrooms.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

import com.kskeskin.backrooms.event.Backrooms;

/** The pistons in the Level 2 city are furniture: they never move. */
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
	@Inject(method = "checkIfExtend", at = @At("HEAD"), cancellable = true)
	private void backrooms$frozenInLevel2(Level level, BlockPos pos, BlockState state, CallbackInfo ci) {
		if ((level.dimension() == Backrooms.LEVEL_2 || level.dimension() == Backrooms.LEVEL_4 || level.dimension() == Backrooms.LEVEL_5)) ci.cancel();
	}
}
