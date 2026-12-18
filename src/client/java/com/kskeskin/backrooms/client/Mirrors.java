package com.kskeskin.backrooms.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;

import com.kskeskin.backrooms.ModEntities;
import com.kskeskin.backrooms.entity.ReflectionEntity;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.world.PoolLayout;

/**
 * Kerem (2026-12-18): the washroom mirrors of the pool levels reflect for real. The rooms themselves are mirrored by
 * the world generator (behind the glass); here every player in a changing room gets a reflection standing in the
 * mirrored room (client-only entities, drawn by ReflectionRenderer).
 */
public final class Mirrors {
	private static final Map<Integer, ReflectionEntity> REFLECTIONS = new HashMap<>();
	private static ClientLevel lastLevel;
	private static int nextId = -2_000_000;

	private Mirrors() {
	}

	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level != lastLevel) {
			REFLECTIONS.clear();
			lastLevel = level;
		}
		if (level == null) return;
		boolean pools = level.dimension() == Backrooms.LEVEL_6 || level.dimension() == Backrooms.LEVEL_7;
		java.util.Set<Integer> wanted = new java.util.HashSet<>();
		if (pools) {
			for (AbstractClientPlayer p : level.players()) {
				if (!p.isAlive() || p.isSpectator()) continue;
				int v = PoolLayout.row(p.getBlockZ());
				if (v < 0 || v >= PoolLayout.MIRROR_V) continue;
				boolean far = p.getZ() >= PoolLayout.LENGTH;
				double plane = PoolLayout.mirrorPlaneZ(far);
				ReflectionEntity r = REFLECTIONS.get(p.getId());
				if (r == null || r.isRemoved()) {
					r = new ReflectionEntity(ModEntities.REFLECTION, level);
					r.setId(nextId--);
					r.source = p.getId();
					r.planeZ = plane;
					r.snapTo(p.getX(), p.getY(), 2 * plane - p.getZ(), 0.0F, 0.0F);
					level.addEntity(r);
					REFLECTIONS.put(p.getId(), r);
				}
				r.planeZ = plane;
				// the entity only has to be near the right spot (culling, loading); the renderer follows the player exactly
				r.setPos(p.getX(), p.getY(), 2 * plane - p.getZ());
				wanted.add(p.getId());
			}
		}
		for (Iterator<Map.Entry<Integer, ReflectionEntity>> it = REFLECTIONS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Integer, ReflectionEntity> e = it.next();
			if (wanted.contains(e.getKey())) continue;
			level.removeEntity(e.getValue().getId(), Entity.RemovalReason.DISCARDED);
			it.remove();
		}
	}
}
