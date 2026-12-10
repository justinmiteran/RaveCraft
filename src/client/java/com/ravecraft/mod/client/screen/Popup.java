package com.ravecraft.mod.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;

/** A popup over a {@link PopupScreen}: while it is open it gets all the input and is drawn above the screen. */
interface Popup extends GuiEventListener {
	/**
	 * Centres the popup on the screen and places its widgets (on opening and on every resize).
	 *
	 * @param screenWidth the screen's width
	 * @param screenHeight the screen's height
	 */
	void layout(int screenWidth, int screenHeight);

	/** Runs once a client tick while the popup is open. */
	default void tick() {
	}

	/** Lets go of what the popup holds, once it is closed. */
	void close();

	/**
	 * Draws the popup above everything the screen drew.
	 *
	 * @param graphics where to draw
	 * @param mouseX the mouse's x
	 * @param mouseY the mouse's y
	 * @param a the partial tick
	 */
	void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a);
}
