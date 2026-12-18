package com.kskeskin.backrooms.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Only ever made on a client, for its own player (a hallucination or a scare figure): never sent to or from the
 * server. {@code variant}: see the constants. The client scare code places it, watches whether it is looked at and
 * removes it.
 */
public class ApparitionEntity extends BackroomsCreature {
	/** Pitch black figure with faint eyes. */
	public static final int SHADOW = 0;
	/** The same, sitting (on a bench). */
	public static final int SITTING = 1;
	/** A pale face (in a window, in the ghost train). */
	public static final int FACE = 2;
	/** Level 6: the figure in the washroom mirror, in a white coat. */
	public static final int COAT = 3;
	/** Level 7: the same figure, its clothes soaked in blood. */
	public static final int COAT_BLOODY = 4;

	public int variant;

	public ApparitionEntity(EntityType<? extends ApparitionEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public void tick() {
		// a picture, not a creature: it stays exactly where it was put
		setDeltaMovement(0, 0, 0);
	}
}
