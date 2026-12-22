package com.ravecraft.mod.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.jspecify.annotations.Nullable;

/** What the digital mixer's screen holds: one treatment of the chosen strip, or the table's effects. */
interface DigitalPage {
	/**
	 * Adds the page's controls.
	 *
	 * @param sink adds a widget to the screen
	 * @param x the screen's left edge
	 * @param y the screen's top
	 */
	void add(Consumer<AbstractWidget> sink, int x, int y);

	/**
	 * Whether the page has a row of wheels under the screen; without one the screen takes that room.
	 *
	 * @return true for a page with wheels
	 */
	default boolean wheels() {
		return false;
	}

	/**
	 * A press on the screen that no control took.
	 *
	 * @param x where, from the screen's left edge
	 * @param y where, from the screen's top
	 * @return whether the page used it
	 */
	default boolean click(double x, double y) {
		return false;
	}

	/**
	 * The control that takes the keys once the page is added.
	 *
	 * @return it, or null when the page asks for none
	 */
	default @Nullable AbstractWidget focus() {
		return null;
	}

	/**
	 * Draws the page's labels, curves and levels; nothing for a page whose controls say it all.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the screen's left edge
	 * @param y the screen's top
	 */
	default void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		// only controls
	}
}
