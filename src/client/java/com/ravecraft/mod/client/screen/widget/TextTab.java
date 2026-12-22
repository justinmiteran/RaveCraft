package com.ravecraft.mod.client.screen.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A tab of a dark screen: a word, on a coloured ground while its page shows. */
public final class TextTab extends AbstractButton {
	/** A tab's height. */
	public static final int HEIGHT = 13;
	private static final int PAD = 6;
	private static final int TEXT_Y = 3;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int IDLE = 0xFF82828C;

	private final int color;
	private final boolean on;
	private final Runnable press;

	/**
	 * A tab as wide as its word.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param text its word
	 * @param color its ground while on
	 * @param on whether its page shows
	 * @param press what a press does
	 */
	public TextTab(int x, int y, Component text, int color, boolean on, Runnable press) {
		super(x, y, Minecraft.getInstance().font.width(text) + 2 * PAD, HEIGHT, text);
		this.color = color;
		this.on = on;
		this.press = press;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (on) {
			graphics.fill(getX(), getY(), getRight(), getBottom(), color);
		}
		Font font = Minecraft.getInstance().font;
		graphics.text(font, getMessage(), getX() + PAD, getY() + TEXT_Y, on || isHoveredOrFocused() ? WHITE : IDLE, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
