package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.Level3LightsPayload;

/**
 * Level 3 on the client: are the tunnel lights on (the hum only plays then), and how far you can see in the dark:
 * 5 blocks without a flashlight, further with your own flashlight on.
 */
public final class Level3Client {
	/** Sight in the dark without / with a flashlight (blocks). */
	public static final float DARK_SIGHT = 5.0F;
	public static final float TORCH_SIGHT = 22.0F;

	private static boolean lightsOn = true;
	private static boolean torch;

	private Level3Client() {
	}

	static void receive(Level3LightsPayload payload) {
		lightsOn = payload.on();
		torch = payload.torch();
	}

	static boolean inLevel3() {
		Minecraft client = Minecraft.getInstance();
		return client.level != null && client.level.dimension() == Backrooms.LEVEL_3;
	}

	/** Lights on (true outside Level 3 as well). */
	public static boolean lightsOn() {
		return !inLevel3() || lightsOn;
	}

	/** Fog end distance to force, or -1 for none. */
	public static float fogEnd() {
		if (!inLevel3() || lightsOn) return -1.0F;
		return torch ? TORCH_SIGHT : DARK_SIGHT;
	}

	static void tick(Minecraft client) {
		if (!inLevel3()) {
			lightsOn = true;
			torch = false;
		}
	}
}
