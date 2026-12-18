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

	/** Runs the effect over the finished frame (world and HUD). A broken shader turns it off instead of crashing. */
	public static void apply(com.mojang.blaze3d.pipeline.RenderTarget target, com.mojang.blaze3d.resource.CrossFrameResourcePool pool) {
		if (failed) return;
		Identifier id = effect();
		if (id == null) return;
		try {
			net.minecraft.client.renderer.PostChain chain = Minecraft.getInstance().getShaderManager()
					.getPostChain(id, net.minecraft.client.renderer.LevelTargetBundle.MAIN_TARGETS);
			if (chain != null) chain.process(target, pool);
		} catch (RuntimeException e) {
			failed = true;
			BackroomsMod.LOGGER.warn("Backrooms: Old TV screen failed, turned off", e);
		}
	}
}
