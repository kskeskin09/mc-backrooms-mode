package com.kskeskin.backrooms.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.entity.decoration.ArmorStand;

/** Level 4 bench legs: a marker armor stand has no hit box, so nobody can hit it, use it or even aim at it. */
@Mixin(ArmorStand.class)
public interface ArmorStandAccessor {
	@Invoker("setMarker")
	void backrooms$setMarker(boolean marker);
}
