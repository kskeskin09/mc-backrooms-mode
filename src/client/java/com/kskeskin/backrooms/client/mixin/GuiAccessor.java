package com.kskeskin.backrooms.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.Gui;

/** Lets NoticeQueue run the action bar note out faster while another note is waiting. */
@Mixin(Gui.class)
public interface GuiAccessor {
	@Accessor("overlayMessageTime")
	int backrooms$getOverlayMessageTime();

	@Accessor("overlayMessageTime")
	void backrooms$setOverlayMessageTime(int time);
}
