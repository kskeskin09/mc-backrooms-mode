package com.kskeskin.backrooms.world;

/** Holds the level layouts for the currently running server (the layouts depend on the world seed). */
public final class LayoutHolder {
	private static volatile Level0Layout layout = new Level0Layout(0L);
	private static volatile Level1Layout level1 = new Level1Layout(0L);
	private static volatile Level2City level2 = new Level2City(0L);
	private static volatile Level3Layout level3 = new Level3Layout(0L);
	private static volatile Level4Layout level4 = new Level4Layout(0L);
	private static volatile Level5Layout level5 = new Level5Layout(0L);

	private LayoutHolder() {
	}

	public static Level0Layout get() {
		return layout;
	}

	public static Level1Layout level1() {
		return level1;
	}

	public static Level2City level2() {
		return level2;
	}

	public static Level3Layout level3() {
		return level3;
	}

	public static Level4Layout level4() {
		return level4;
	}

	public static Level5Layout level5() {
		return level5;
	}

	public static void setLevel5Seed(long seed) {
		if (level5.seed() != seed) level5 = new Level5Layout(seed);
	}

	public static void setLevel4Seed(long seed) {
		if (level4.seed() != seed) level4 = new Level4Layout(seed);
	}

	public static void setLevel3Seed(long seed) {
		if (level3.seed() != seed) level3 = new Level3Layout(seed);
	}

	public static void setLevel2Seed(long seed) {
		if (level2.seed() != seed) level2 = new Level2City(seed);
	}

	public static void setSeed(long seed) {
		if (layout.seed() != seed) layout = new Level0Layout(seed);
	}

	public static void setLevel1Seed(long seed) {
		if (level1.seed() != seed) level1 = new Level1Layout(seed);
	}
}
