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
	/** Level 4: a far-off PA chime and an announcement nobody can make out (tools/make_level4_sounds.py). */
	public static final SoundEvent STATION_ANNOUNCE = register("station_announce");
	/** Static hiss/crackle when sanity is below half (tools/make_static.py). */
	public static final SoundEvent STATIC = register("static");
	/** Ringing in the ears, louder the lower the sanity (tools/make_tinnitus.py). */
	public static final SoundEvent TINNITUS = register("tinnitus");
	/** Level 2: air-raid siren from the exit flat (tools/make_siren.py). */
	public static final SoundEvent SIREN = register("siren");
	/** Flashlight push switch (tools/make_player_sounds.py). */
	public static final SoundEvent FLASHLIGHT_CLICK_ON = register("flashlight_click_on");
	public static final SoundEvent FLASHLIGHT_CLICK_OFF = register("flashlight_click_off");
	/** Out of breath while stamina refills: one breathing cycle each, heavier = lower stamina (tools/make_player_sounds.py). */
	public static final SoundEvent BREATH_HEAVY = register("breath_heavy");
	public static final SoundEvent BREATH_MEDIUM = register("breath_medium");
	public static final SoundEvent BREATH_LIGHT = register("breath_light");

	/** Level 3: the Weeping's crying (4-5 s, heard 80 blocks away) and its steps, like dry twigs cracking (tools/make_level3_sounds.py). */
	public static final SoundEvent WEEPER_CRY = register("weeper_cry");
	public static final SoundEvent WEEPER_STEP = register("weeper_step");
	/** Level 3: the Weeping catching someone: the same weeping/moaning voice, much louder (heard 128 blocks away). */
	public static final SoundEvent WEEPER_SCREAM = register("weeper_scream");
	/** Level 3: the power cut (a heavy "pat" as everything goes dark) and the power coming back. */
	public static final SoundEvent POWER_CUT = register("power_cut");
	public static final SoundEvent POWER_ON = register("power_on");

	/** Level 5: a ghost train rushing out of the fog (rising, cut off by the game at its loudest) and trains far away (tools/make_level5_sounds.py). */
	public static final SoundEvent GHOST_TRAIN = register("ghost_train");
	public static final SoundEvent DISTANT_TRAIN = register("distant_train");
	public static final SoundEvent RAIL_AMBIENCE = register("rail_ambience");

	public static final SoundEvent POOL_FLOW = register("pool_flow");

	// ---- scares and chases (tools/make_scare_sounds.py)
	/** Level 4: crackly, broken PA voice: "train is coming" (twice), after the usual chime. */
	public static final SoundEvent TRAIN_ANNOUNCE = register("train_announce");
	/** Level 4: the real train rushing in and through the station (horn, roar, wheels). */
	public static final SoundEvent TRAIN_PASS = register("train_pass");
	/** Level 4: the train's deep horn as it comes in (no subtitle: "Train" already shows). */
	public static final SoundEvent TRAIN_HORN = register("train_horn");
	/** The jumpscare: a harsh shriek and a hit. */
	public static final SoundEvent JUMPSCARE = register("jumpscare");
	/** Three knocks on the wall right beside you. */
	public static final SoundEvent WALL_KNOCK = register("wall_knock");
	/** Level 0: something running on the wet carpet in the dark. */
	public static final SoundEvent RUNNING_STEPS = register("running_steps");
	/** Level 0: the same running, as a loop (its speed and loudness follow the dark corridor). */
	public static final SoundEvent RUNNING_LOOP = register("running_loop");
	/** Level 1: a car alarm far away in the garage, 3-4 s. */
	public static final SoundEvent CAR_ALARM = register("car_alarm");
	/** Level 1: the Watchman has seen you. */
	public static final SoundEvent WATCHMAN_SPOT = register("watchman_spot");
	/** Level 1: the Watchman's lantern creaking as it walks. */
	public static final SoundEvent LANTERN_CREAK = register("lantern_creak");
	/** Level 5: the runner coming down the rails (fast bare feet on sleepers, rasping breath). */
	public static final SoundEvent RUNNER_RUSH = register("runner_rush");
	/** Level 5: the ground shakes, a deep rumble through the rails. */
	public static final SoundEvent RAIL_RUMBLE = register("rail_rumble");
	/** A short dissonant sting when something is seen (or vanishes). */
	public static final SoundEvent SCARE_STING = register("scare_sting");
	/** Hallucination: slow footsteps right behind you. */
	public static final SoundEvent FOOTSTEPS_BEHIND = register("footsteps_behind");
	/** Level 7: thick bubbles coming up through the blood. */
	public static final SoundEvent BLOOD_BUBBLES = register("blood_bubbles");
	/** Level 7: the hand bursting out of the blood and grabbing. */
	public static final SoundEvent HAND_GRAB = register("hand_grab");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = BackroomsMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
