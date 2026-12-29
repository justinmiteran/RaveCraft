package com.ravecraft.mod.client.screen;

import java.util.function.DoubleUnaryOperator;
import java.util.function.IntToDoubleFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A pane of dark glass with a grid and a curve: what a treatment of the digital mixer does to the sound. */
final class CurvePane {
	/** The colour of the glass. */
	static final int GLASS = 0xFF0D1216;
	private static final int GRID = 0xFF1E282E;
	private static final int OUTLINE = 0xFF050709;
	private static final int COLUMNS = 4;
	private static final int LEVELS_W = 220;
	/** The colour of the numbers on a pane. */
	static final int MARK = 0xFF5A646C;
	private static final int MARK_INSET = 3;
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
		glass(graphics, x, y, w, h);
		for (int i = 1; i < COLUMNS; i++) {
			graphics.fill(x + w * i / COLUMNS, y + 1, x + w * i / COLUMNS + 1, y + h - 1, GRID);
		}
		graphics.fill(x + 1, y + h / 2, x + w - 1, y + h / 2 + 1, GRID);
		curve(graphics, new int[] {x, y, w, h}, height, VoieStrip.TURQUOISE);
	}

	/**
	 * Draws a curve on a pane already drawn.
	 *
	 * @param graphics where to draw
	 * @param area the pane's left edge, top, width and height, outline included
	 * @param height the curve's height in each column, as {@link #draw} takes it
	 * @param color the curve's colour
	 */
	static void curve(GuiGraphicsExtractor graphics, int[] area, IntToDoubleFunction height, int color) {
		int x = area[0];
		int y = area[1];
		int w = area[2];
		int h = area[3];
		int last = row(height.applyAsDouble(0), h);
		for (int i = 0; i < w - 2; i++) {
			int row = row(height.applyAsDouble(i), h);
			graphics.fill(x + 1 + i, y + Math.min(last, row), x + 2 + i, y + Math.max(last, row) + 1, color);
			last = row;
		}
	}

	/**
	 * Draws a vertical line of the grid across a pane, dashed or not.
	 *
	 * @param graphics where to draw
	 * @param x the line's column
	 * @param y the pane's top
	 * @param h the pane's height, outline included
	 * @param dashed whether it is dashed
	 */
	static void line(GuiGraphicsExtractor graphics, int x, int y, int h, boolean dashed) {
		for (int row = y + 1; row < y + h - 1; row += dashed ? 2 : h) {
			graphics.fill(x, row, x + 1, dashed ? row + 1 : y + h - 1, dashed ? MARK : GRID);
		}
	}

	/** Draws an empty pane. */
	static void glass(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
		graphics.fill(x, y, x + w, y + h, OUTLINE);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, GLASS);
	}

	/**
	 * Draws a pane, in the screen of the digital mixer, that shows the level out for each level in, from -60 to 0 dB,
	 * with a mark for each column of the grid.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param x the screen's left edge
	 * @param y the screen's top
	 * @param outDb the level out for each level in, in decibels
	 */
	static void levels(GuiGraphicsExtractor graphics, Font font, int x, int y, DoubleUnaryOperator outDb) {
		int left = x + DigitalLayout.GLASS_X;
		int top = y + DigitalLayout.GLASS_Y;
		draw(graphics, left, top, LEVELS_W, DigitalLayout.GLASS_H,
				i -> 1 - outDb.applyAsDouble(FLOOR_DB * (1 - i / (LEVELS_W - SIDES))) / FLOOR_DB);
		for (int i = 0; i < COLUMNS; i++) {
			String mark = Integer.toString((int) FLOOR_DB * (COLUMNS - i) / COLUMNS);
			graphics.text(font, mark, left + LEVELS_W * i / COLUMNS + MARK_INSET, top + MARK_INSET, MARK, false);
		}
	}

	/** How far under the top of a pane a height sits, in pixels. */
	static int row(double height, int h) {
		return h - 2 - (int) Math.round(Math.clamp(height, 0.0, 1.0) * (h - 3));
	}
}
