package com.ravecraft.mod.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.jspecify.annotations.Nullable;

/** What the digital mixer's panel holds: one treatment of the chosen strip, or the table's effects. */
interface DigitalPage {
	/**
	 * Adds the page's controls.
	 *
	 * @param sink adds a widget to the screen
	 * @param x the panel's left edge
	 * @param y the panel's top
	 */
	void add(Consumer<AbstractWidget> sink, int x, int y);

	/**
	 * The control that takes the keys once the page is added.
	 *
	 * @return it, or null when the page asks for none
	 */
	default @Nullable AbstractWidget focus() {
		return null;
	}

	/**
	 * Draws the page's labels, curves and levels.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the panel's left edge
	 * @param y the panel's top
	 */
	void draw(GuiGraphicsExtractor graphics, Font font, int x, int y);
}
