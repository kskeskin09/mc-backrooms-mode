package com.kskeskin.backrooms.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Only ever made on a client: a player's reflection in a washroom mirror (Level 6/7). It stands in the mirrored room
 * behind the glass; the client renderer draws the player {@link #source} mirrored at the plane z = {@link #planeZ}.
 */
public class ReflectionEntity extends ApparitionEntity {
	/** Entity id of the reflected player. */
	public int source = -1;
	public double planeZ;

	public ReflectionEntity(EntityType<? extends ApparitionEntity> type, Level level) {
		super(type, level);
	}
}
