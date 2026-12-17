package com.kskeskin.backrooms.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Backrooms settings (Kerem): voice chat on/off, hold V or press V to switch it on and off, microphone and voice
 * volume, and the screen type (normal / Old TV Camera).
 */
public final class BackroomsSettingsScreen extends Screen {
	private final Screen parent;

	public BackroomsSettingsScreen(Screen parent) {
		super(Component.translatable("backrooms.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		BackroomsConfig c = BackroomsConfig.get();
		int x = width / 2 - 100, y = height / 4, w = 200, step = 24;
		addRenderableWidget(CycleButton.onOffBuilder(c.voiceEnabled)
				.create(x, y, w, 20, Component.translatable("backrooms.settings.voice"), (b, v) -> {
					c.voiceEnabled = v;
					c.save();
				}));
		y += step;
		addRenderableWidget(CycleButton.<BackroomsConfig.VoiceMode>builder(
						m -> Component.translatable("backrooms.settings.voice_mode." + m.name().toLowerCase(java.util.Locale.ROOT)), c.voiceMode)
				.withValues(BackroomsConfig.VoiceMode.values())
				.create(x, y, w, 20, Component.translatable("backrooms.settings.voice_mode"), (b, v) -> {
					c.voiceMode = v;
					c.save();
				}));
		y += step;
		addRenderableWidget(new Slider(x, y, w, "backrooms.settings.mic", c.micGain / 2.0, v -> c.micGain = v * 2.0));
		y += step;
		addRenderableWidget(new Slider(x, y, w, "backrooms.settings.voice_volume", c.voiceVolume / 2.0, v -> c.voiceVolume = v * 2.0));
		y += step;
		addRenderableWidget(CycleButton.<BackroomsConfig.ScreenMode>builder(
						m -> Component.translatable("backrooms.settings.screen." + m.name().toLowerCase(java.util.Locale.ROOT)), c.screen)
				.withValues(BackroomsConfig.ScreenMode.values())
				.create(x, y, w, 20, Component.translatable("backrooms.settings.screen"), (b, v) -> {
					c.screen = v;
					c.save();
				}));
		y += step + 12;
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, y, w, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(font, title, width / 2, height / 4 - 24, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		BackroomsConfig.get().save();
		Minecraft.getInstance().gui.setScreen(parent);
	}

	private static final class Slider extends AbstractSliderButton {
		private final String key;
		private final java.util.function.DoubleConsumer apply;

		Slider(int x, int y, int w, String key, double value, java.util.function.DoubleConsumer apply) {
			super(x, y, w, 20, Component.empty(), Math.max(0.0, Math.min(1.0, value)));
			this.key = key;
			this.apply = apply;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable(key, (int) Math.round(value * 200) + "%"));
		}

		@Override
		protected void applyValue() {
			apply.accept(value);
			BackroomsConfig.get().save();
		}
	}
}
