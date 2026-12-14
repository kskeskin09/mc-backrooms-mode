package com.kskeskin.backrooms.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.kskeskin.backrooms.net.KeypadCodePayload;
import com.kskeskin.backrooms.net.KeypadResultPayload;
import com.kskeskin.backrooms.net.KeypadOpenPayload;

/**
 * Level 4 (Kerem): the keypad of an exit door. Ten digit keys; after the 4th digit the code is checked at once:
 * right = green, wrong = the display blinks red for a second and is cleared.
 */
public final class KeypadScreen extends Screen {
	private static final int KEY = 24, GAP = 4;
	private final BlockPos pos;
	private final StringBuilder typed = new StringBuilder();
	private Button display;
	/** Ticks left of the red blink / until the screen closes after green; -1 = none. */
	private int redLeft = -1, greenLeft = -1;
	private boolean waiting;

	private KeypadScreen(BlockPos pos) {
		super(Component.translatable("block.backrooms.keypad"));
		this.pos = pos;
	}

	static void open(KeypadOpenPayload payload) {
		Minecraft.getInstance().gui.setScreen(new KeypadScreen(payload.pos()));
	}

	static void result(KeypadResultPayload payload) {
		if (Minecraft.getInstance().gui.screen() instanceof KeypadScreen s) s.answer(payload.ok());
	}

	@Override
	protected void init() {
		int cx = width / 2, top = height / 2 - 2 * (KEY + GAP) - 10;
		display = Button.builder(Component.empty(), b -> { }).bounds(cx - (3 * KEY + 2 * GAP) / 2, top, 3 * KEY + 2 * GAP, 20).build();
		display.active = false;
		addRenderableWidget(display);
		// 1 2 3 / 4 5 6 / 7 8 9 / _ 0 _
		for (int i = 0; i < 10; i++) {
			int digit = i == 9 ? 0 : i + 1;
			int col = i == 9 ? 1 : i % 3, row = i == 9 ? 3 : i / 3;
			int x = cx - (3 * KEY + 2 * GAP) / 2 + col * (KEY + GAP);
			int y = top + 24 + row * (KEY + GAP);
			addRenderableWidget(Button.builder(Component.literal(Integer.toString(digit)), b -> press(digit)).bounds(x, y, KEY, KEY).build());
		}
		refresh();
	}

	private void press(int digit) {
		if (waiting || redLeft >= 0 || greenLeft >= 0 || typed.length() >= 4) return;
		typed.append(digit);
		refresh();
		if (typed.length() == 4) {
			waiting = true;
			ClientPlayNetworking.send(new KeypadCodePayload(pos, typed.toString()));
		}
	}

	private void answer(boolean ok) {
		waiting = false;
		if (ok) greenLeft = 25;
		else redLeft = 20;
		refresh();
	}

	private void refresh() {
		if (display == null) return;
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < 4; i++) s.append(i < typed.length() ? typed.charAt(i) : '_').append(i < 3 ? " " : "");
		ChatFormatting colour = greenLeft >= 0 ? ChatFormatting.GREEN
				: redLeft >= 0 ? ((redLeft / 4) % 2 == 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED)
				: ChatFormatting.WHITE;
		display.setMessage(Component.literal(s.toString()).withStyle(colour));
	}

	@Override
	public void tick() {
		super.tick();
		if (redLeft >= 0) {
			redLeft--;
			if (redLeft < 0) typed.setLength(0);
			refresh();
		}
		if (greenLeft >= 0 && --greenLeft < 0) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
