package com.kskeskin.backrooms.check;

import com.kskeskin.backrooms.client.render.WeeperModel;

/**
 * CI only (not in the jar): bakes the mod's entity models the way the game does when it loads its resources, so a
 * model that can't be built (a missing part) fails the build instead of giving a black screen at start-up.
 */
public final class ModelCheck {
	public static void main(String[] args) {
		new WeeperModel(WeeperModel.createLayer().bakeRoot());
		System.out.println("MODELS_OK");
	}
}
