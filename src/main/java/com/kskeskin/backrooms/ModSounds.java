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
	/** Level 1 motion sensor light: relay click + slightly high "tink" when it turns on, a softer click when off (tools/make_level1_sounds.py). */
	public static final SoundEvent SENSOR_LIGHT_ON = register("sensor_light_on");
	public static final SoundEvent SENSOR_LIGHT_OFF = register("sensor_light_off");
	/** Level 1: muffled water drops far away in the garage. */
	public static final SoundEvent WATER_DRIP = register("water_drip");
	/** Level 2: air-raid siren from the exit flat (tools/make_siren.py). */
	public static final SoundEvent SIREN = register("siren");
	/** Flashlight push switch (tools/make_player_sounds.py). */
	public static final SoundEvent FLASHLIGHT_CLICK_ON = register("flashlight_click_on");
	public static final SoundEvent FLASHLIGHT_CLICK_OFF = register("flashlight_click_off");
	/** Out of breath while stamina refills: one breathing cycle each, heavier = lower stamina (tools/make_player_sounds.py). */
	public static final SoundEvent BREATH_HEAVY = register("breath_heavy");
	public static final SoundEvent BREATH_MEDIUM = register("breath_medium");
	public static final SoundEvent BREATH_LIGHT = register("breath_light");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = BackroomsMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
