package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.client.config.BackroomsConfig;

/** The "Old TV Camera" screen (Kerem, in the Backrooms settings): which post effect, crackling more as sanity drops. */
public final class OldTv {
	private OldTv() {
	}

	public static Identifier effect() {
		if (BackroomsConfig.get().screen != BackroomsConfig.ScreenMode.OLD_TV) return null;
		Minecraft client = Minecraft.getInstance();
		// only in the Backrooms (Kerem): the normal world before the collapse stays normal
		if (client.level == null || client.player == null || !com.kskeskin.backrooms.event.Backrooms.isBackrooms(client.level.dimension())) return null;
		Float s = client.player.getAttached(ModAttachments.SANITY);
		float sanity = s == null ? 20.0F : s;
		int level = sanity >= 15.0F ? 0 : sanity >= 10.0F ? 1 : sanity >= 5.0F ? 2 : 3;
		return BackroomsMod.id("old_tv_" + level);
	}

	private static boolean failed;
	/** The world pass ran this frame (before the HUD); otherwise the end-of-frame hook runs it (HUD then gets masked). */
	private static boolean worldDone;

	/** Before the HUD: the tube, bulge, fringes and vignette over the world only. */
	public static void applyWorld(com.mojang.blaze3d.pipeline.RenderTarget target, com.mojang.blaze3d.resource.CrossFrameResourcePool pool) {
		worldDone = run(effect(), target, pool);
	}

	/** After the HUD: tint, scanlines and grain over everything (HUD included), so the HUD stays in front. */
	public static void apply(com.mojang.blaze3d.pipeline.RenderTarget target, com.mojang.blaze3d.resource.CrossFrameResourcePool pool) {
		Identifier id = effect();
		if (id != null && !worldDone) run(id, target, pool);
		worldDone = false;
		if (id != null) run(BackroomsMod.id(id.getPath().replace("old_tv_", "old_tv_style_")), target, pool);
	}

	private static boolean run(Identifier id, com.mojang.blaze3d.pipeline.RenderTarget target, com.mojang.blaze3d.resource.CrossFrameResourcePool pool) {
		if (failed || id == null) return false;
		try {
			net.minecraft.client.renderer.PostChain chain = Minecraft.getInstance().getShaderManager()
					.getPostChain(id, net.minecraft.client.renderer.LevelTargetBundle.MAIN_TARGETS);
			if (chain == null) return false;
			chain.process(target, pool);
			return true;
		} catch (RuntimeException e) {
			failed = true;
			BackroomsMod.LOGGER.warn("Backrooms: Old TV screen failed, turned off", e);
			return false;
		}
	}

	// ---- the picture keeps flickering while the game is paused (Kerem): shader time runs on the real clock then

	private static boolean paused;
	private static long pauseGameTime, pauseStartNanos;

	/** Game time for the shaders' GameTime: the real clock while paused with the Old TV on. */
	public static long shaderGameTime(long gameTime) {
		Minecraft client = Minecraft.getInstance();
		if (!client.isPaused() || effect() == null) {
			paused = false;
			return gameTime;
		}
		if (!paused) {
			paused = true;
			pauseGameTime = gameTime;
			pauseStartNanos = System.nanoTime();
		}
		return pauseGameTime + (System.nanoTime() - pauseStartNanos) / 50_000_000L;
	}

	public static float shaderPartialTick(float partial) {
		if (!paused) return partial;
		return ((System.nanoTime() - pauseStartNanos) % 50_000_000L) / 50_000_000.0F;
	}
}
