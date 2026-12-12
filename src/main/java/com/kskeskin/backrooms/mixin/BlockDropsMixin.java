package com.kskeskin.backrooms.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import com.kskeskin.backrooms.event.Backrooms;

/** Nothing in the Backrooms ever drops as an item (a half door that pops off, a torch that loses its wall ...). */
@Mixin(Block.class)
public abstract class BlockDropsMixin {
	@Inject(method = "popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private static void backrooms$noDrops(Level level, BlockPos pos, ItemStack stack, CallbackInfo ci) {
		if (Backrooms.isBackrooms(level.dimension())) ci.cancel();
	}
}
