package com.kskeskin.backrooms;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	/** Procedurally synthesised fluorescent ballast hum (see tools/make_hum.py). */
	public static final SoundEvent FLUORESCENT_HUM = register("fluorescent_hum");
	/** Flickering tube turning on (tick + buzz) / off (tick); see tools/make_flicker.py. */
	public static final SoundEvent LIGHT_FLICKER_ON = register("light_flicker_on");
	public static final SoundEvent LIGHT_FLICKER_OFF = register("light_flicker_off");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = BackroomsMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
