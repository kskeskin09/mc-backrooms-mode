package com.kskeskin.backrooms.client.config;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * The mod's own settings (Kerem), kept per player in config/backrooms.json: voice chat and the screen type.
 * Changed in the Backrooms settings screen (a button in the pause menu).
 */
public final class BackroomsConfig {
	public enum VoiceMode { HOLD, TOGGLE }

	public enum ScreenMode { NORMAL, OLD_TV }

	public boolean voiceEnabled = true;
	public VoiceMode voiceMode = VoiceMode.HOLD;
	/** 0..2, 1 = as it comes from the microphone. */
	public double micGain = 1.0;
	/** 0..2, how loud the others are. */
	public double voiceVolume = 1.0;
	public ScreenMode screen = ScreenMode.NORMAL;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static BackroomsConfig instance;

	public static BackroomsConfig get() {
		if (instance == null) instance = load();
		return instance;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("backrooms.json");
	}

	private static BackroomsConfig load() {
		Path f = file();
		if (Files.exists(f)) {
			try (Reader r = Files.newBufferedReader(f)) {
				BackroomsConfig c = GSON.fromJson(r, BackroomsConfig.class);
				if (c != null) {
					if (c.voiceMode == null) c.voiceMode = VoiceMode.HOLD;
					if (c.screen == null) c.screen = ScreenMode.NORMAL;
					return c;
				}
			} catch (Exception e) {
				BackroomsMod.LOGGER.warn("Backrooms: could not read {}: {}", f, e.toString());
			}
		}
		return new BackroomsConfig();
	}

	public void save() {
		try {
			Files.createDirectories(file().getParent());
			try (Writer w = Files.newBufferedWriter(file())) {
				GSON.toJson(this, w);
			}
		} catch (Exception e) {
			BackroomsMod.LOGGER.warn("Backrooms: could not save settings: {}", e.toString());
		}
	}
}
