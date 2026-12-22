package com.ravecraft.mod.client.screen.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** The small arrow that folds a screen away, or opens it again. */
public final class FoldArrow extends AbstractButton {
	/** The button's side. */
	public static final int SIZE = 11;
	private static final int GROUND = 0xFF3A3A40;
	private static final int HOVERED = 0xFF5A5A64;
	private static final int ARROW = 0xFFFFFFFF;
	private static final int ROWS = 4;
	private static final int INSET = 2;
	private static final int FIRST_ROW = 3;

	private final boolean folded;
	private final Runnable press;

	/**
	 * An arrow that points up while the screen is open, down while it is folded.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param folded whether the screen is folded
	 * @param tip what a press does, in words
	 * @param press what a press does
	 */
	public FoldArrow(int x, int y, boolean folded, Component tip, Runnable press) {
		super(x, y, SIZE, SIZE, tip);
		this.folded = folded;
		this.press = press;
		setTooltip(Tooltip.create(tip));
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.fill(getX(), getY(), getRight(), getBottom(), isHoveredOrFocused() ? HOVERED : GROUND);
		for (int i = 0; i < ROWS; i++) {
			int row = getY() + FIRST_ROW + (folded ? i : ROWS - i);
			graphics.fill(getX() + INSET + i, row, getRight() - INSET - i, row + 1, ARROW);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
