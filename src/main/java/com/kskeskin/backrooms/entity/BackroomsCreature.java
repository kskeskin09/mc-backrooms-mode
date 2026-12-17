package com.kskeskin.backrooms.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Base of the Backrooms' chasers (Watchman, runner, train, hand): nothing hurts them, nothing pushes them, they are
 * never saved with the world (the level code keeps track of them) and never despawn on their own.
 */
public abstract class BackroomsCreature extends PathfinderMob {
	public static final ResourceKey<DamageType> WATCHMAN = key("watchman");
	public static final ResourceKey<DamageType> RUNNER = key("runner");
	public static final ResourceKey<DamageType> TRAIN = key("train");
	public static final ResourceKey<DamageType> BLOOD = key("blood");

	protected BackroomsCreature(EntityType<? extends BackroomsCreature> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	private static ResourceKey<DamageType> key(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, BackroomsMod.id(name));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	/** Kills the player outright with its own death message (real death screen, like everywhere in the Backrooms). */
	public static void kill(ServerLevel level, ServerPlayer player, ResourceKey<DamageType> type, Entity by) {
		DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), by);
		player.hurtServer(level, source, Float.MAX_VALUE);
	}

	/** Damage of the given type without an attacker. */
	public static void hurt(ServerLevel level, ServerPlayer player, ResourceKey<DamageType> type, float amount) {
		DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type));
		player.hurtServer(level, source, amount);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	/** Players this one may hunt: alive, in the same level, not watching (spectator) and not building (creative). */
	protected static boolean huntable(ServerPlayer p, Level level) {
		return p.level() == level && p.isAlive() && !p.isSpectator() && !p.isCreative();
	}
}
