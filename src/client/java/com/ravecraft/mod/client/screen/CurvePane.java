package com.ravecraft.mod.client.screen;

import java.util.function.DoubleUnaryOperator;
import java.util.function.IntToDoubleFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A pane of dark glass with a grid and a curve: what a treatment of the digital mixer does to the sound. */
final class CurvePane {
	private static final int GLASS = 0xFF0D1216;
	private static final int GRID = 0xFF1E282E;
	private static final int OUTLINE = 0xFF050709;
	private static final int COLUMNS = 4;
	private static final double FLOOR_DB = -60;
	/** A pane's outline on both sides, and the last column. */
	private static final double SIDES = 3;

	private CurvePane() {
	}

	/**
	 * Draws the pane.
	 *
	 * @param graphics where to draw
	 * @param x the left edge
	 * @param y the top
	 * @param w the width, outline included
	 * @param h the height, outline included
	 * @param height the curve's height in each column inside the outline, from 0 at the bottom to 1 at the top; past
	 *            them, it runs along the edge
	 */
	static void draw(GuiGraphicsExtractor graphics, int x, int y, int w, int h, IntToDoubleFunction height) {
		graphics.fill(x, y, x + w, y + h, OUTLINE);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, GLASS);
		for (int i = 1; i < COLUMNS; i++) {
			graphics.fill(x + w * i / COLUMNS, y + 1, x + w * i / COLUMNS + 1, y + h - 1, GRID);
		}
		graphics.fill(x + 1, y + h / 2, x + w - 1, y + h / 2 + 1, GRID);
		int last = row(height.applyAsDouble(0), h);
		for (int i = 0; i < w - 2; i++) {
			int row = row(height.applyAsDouble(i), h);
			graphics.fill(x + 1 + i, y + Math.min(last, row), x + 2 + i, y + Math.max(last, row) + 1,
					VoieStrip.TURQUOISE);
			last = row;
		}
	}

	/** Draws a square pane that shows the level out for each level in, from -60 to 0 dB. */
	static void levels(GuiGraphicsExtractor graphics, int x, int y, int size, DoubleUnaryOperator outDb) {
		draw(graphics, x, y, size, size,
				i -> 1 - outDb.applyAsDouble(FLOOR_DB * (1 - i / (size - SIDES))) / FLOOR_DB);
	}

	/** How far under the top of a pane a height sits, in pixels. */
	static int row(double height, int h) {
		return h - 2 - (int) Math.round(Math.clamp(height, 0.0, 1.0) * (h - 3));
	}
}
