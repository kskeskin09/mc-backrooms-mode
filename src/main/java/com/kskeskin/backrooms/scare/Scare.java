package com.kskeskin.backrooms.scare;

/**
 * The scares (Kerem's plan, 2026-12-17). The server's director ({@code event.Scares}) decides when and which; most of
 * them are carried out on the client of the one player they are for (only they see or hear it), who answers
 * {@code ScareDonePayload} so the server takes the sanity. Chases (Watchman, runner, train, hand) are server entities.
 */
public final class Scare {
	// ---- for every level (hallucinations below half sanity) and the big one
	public static final int JUMPSCARE = 0;
	/** A figure at the edge of the view; gone when you turn to it. */
	public static final int SILHOUETTE = 1;
	/** Caught by the Watchman: his face over the whole screen, right before you die. */
	public static final int WATCHMAN_JUMPSCARE = 3;
	/** Slow steps right behind you. */
	public static final int STEPS_BEHIND = 2;
	// ---- Level 0
	/** Hum stops, the lights go out towards you until only yours are left, something runs in the dark; then all back on. */
	public static final int DARK_CORRIDOR = 10;
	/** A figure at the end of the corridor, gone when you look at it. */
	public static final int CORRIDOR_FIGURE = 11;
	/** Knocks on the wall right beside you. */
	public static final int WALL_KNOCK = 12;
	// ---- Level 1
	/** A car alarm far away, 3-4 s (Kerem). */
	public static final int CAR_ALARM = 20;
	// ---- Level 2
	public static final int ROOF_FIGURE = 30;
	public static final int WINDOW_FACE = 31;
	// ---- Level 3
	/** A writing on the wall changes while you look at it. */
	public static final int WRITING = 40;
	// ---- Level 4
	/** Somebody sitting on a bench across the tracks; gone when you look again or come close. */
	public static final int BENCH_FIGURE = 50;
	/** The broken "train is coming" announcement (to everybody in Level 4, before the train). */
	public static final int TRAIN_ANNOUNCE = 51;
	// ---- Level 5
	/** A far lamp flares white and dies. */
	public static final int LAMP_GLARE = 61;
	/** The rails shake like a small earthquake, the view too. */
	public static final int RUMBLE = 62;
	// ---- Level 6 / 8
	/** Lights go out in a row down the hall and come straight back. */
	public static final int LIGHT_ROW = 71;
	/** The next time you look into a washroom mirror, somebody stands behind you. */
	public static final int MIRROR = 72;
	/** A cabin door slams open and shut a few times within a second (server side). */
	public static final int CABIN_DOOR = 70;
	/** Level 7: more blood stains, spreading. */
	public static final int STAINS = 80;
	/** Level 7: bubbles coming up through the blood. */
	public static final int BUBBLES = 81;
	/** Level 7: the hand has you; pulls you down (client keeps pushing the player down for a moment). */
	public static final int PULLED_DOWN = 82;

	private Scare() {
	}

	/**
	 * Sanity (out of 20) a scare takes when it happened. Kept small (Kerem, 2026-12-18): scares nibble at sanity but
	 * don't use it up; with a small scare every ~1.5 min that is ~2-4 points (10-20 %) an hour.
	 */
	public static float sanityCost(int kind) {
		return switch (kind) {
			case JUMPSCARE -> 0.5F;
			case DARK_CORRIDOR -> 0.4F;
			case SILHOUETTE, CORRIDOR_FIGURE, ROOF_FIGURE, WINDOW_FACE, BENCH_FIGURE, MIRROR, WRITING -> 0.2F;
			default -> 0.1F;
		};
	}

	/** Scares alone never take sanity below this (a quarter): the rest is up to the levels' own drain. */
	public static final float FLOOR = 5.0F;
}
