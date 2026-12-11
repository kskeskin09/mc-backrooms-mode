package com.kskeskin.backrooms.world;

/** Holds the Level 0 layout for the currently running server (the layout depends on the world seed). */
public final class LayoutHolder {
	private static volatile Level0Layout layout = new Level0Layout(0L);

	private LayoutHolder() {
	}

	public static Level0Layout get() {
		return layout;
	}

	public static void setSeed(long seed) {
		if (layout.seed() != seed) layout = new Level0Layout(seed);
	}
}
