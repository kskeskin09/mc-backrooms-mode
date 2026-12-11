package com.kskeskin.backrooms;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	/** Procedurally synthesised fluorescent ballast hum (see tools/make_hum.py). */
	public static final SoundEvent FLUORESCENT_HUM = register("fluorescent_hum");
	/** Buzz-click of a flickering tube (see tools/make_flicker.py). */
	public static final SoundEvent LIGHT_FLICKER = register("light_flicker");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = BackroomsMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
