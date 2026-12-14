package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.kskeskin.backrooms.ModAttachments;

/**
 * In the Backrooms the hunger bar is replaced by a sanity bar: ten little brains, drawn pixel by pixel.
 */
public final class SanityHud {
	// 9x9 brain icon. O = outline, P = pink, L = highlight, D = fold shadow
	private static final String[] BRAIN = {
			".OOO.OOO.",
			"OPPLOPLPO",
			"OPDPOPPDO",
			"OPPDODPPO",
			"OLPPOPPLO",
			"OPDPOPDPO",
			".OPPOPPO.",
			"..OOOPO..",
			".....O...",
	};
	private static final int OUTLINE = 0xFF2A1020;
	private static final int PINK = 0xFFE3829F;
	private static final int LIGHT = 0xFFF6C1D2;
	private static final int FOLD = 0xFFB55574;
	private static final int EMPTY = 0xFF3A2430;

	private SanityHud() {
	}

	static float sanity(Minecraft client) {
		if (client.player == null) return 20;
		Float v = client.player.getAttached(ModAttachments.SANITY);
		return v == null ? 20 : v;
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		float value = sanity(client);
		int right = g.guiWidth() / 2 + 91;
		int y = g.guiHeight() - 39;
		boolean shaky = value <= 6;
		for (int i = 0; i < 10; i++) {
			int x = right - i * 8 - 9;
			int dy = shaky && client.player.tickCount % (3 + i) == 0 ? 1 : 0;
			float fill = Math.max(0, Math.min(2, value - i * 2)); // 0 = empty, 1 = half, 2 = full
			drawBrain(g, x, y + dy, fill);
		}
	}

	private static void drawBrain(GuiGraphicsExtractor g, int x, int y, float fill) {
		for (int row = 0; row < 9; row++) {
			String line = BRAIN[row];
			for (int col = 0; col < 9; col++) {
				char c = line.charAt(col);
				if (c == '.') continue;
				int color;
				if (c == 'O') {
					color = OUTLINE;
				} else if (fill >= 2 || (fill >= 1 && col >= 4)) {   // half: the left half goes first (Kerem)
					color = c == 'L' ? LIGHT : c == 'D' ? FOLD : PINK;
				} else {
					color = EMPTY;
				}
				g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
			}
		}
	}
}
