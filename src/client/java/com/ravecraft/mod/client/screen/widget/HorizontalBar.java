package com.ravecraft.mod.client.screen.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The thin bar under columns that do not all fit: it shows which ones are on screen, and the wheel moves them. */
public final class HorizontalBar {
	public static final int HEIGHT = 3;
	private static final int TRACK = 0xFF2A2A30;
	private static final int THUMB = 0xFFAFAFB6;

	private HorizontalBar() {
	}

	/**
	 * The columns on screen.
	 *
	 * @param total how many columns there are
	 * @param shown how many are on screen
	 * @param scroll the first one on screen
	 */
	public record Columns(int total, int shown, int scroll) {
	}

	/**
	 * Draws the bar; nothing when every column is on screen.
	 *
	 * @param graphics where to draw
	 * @param x the bar's left edge
	 * @param y the bar's top
	 * @param w the bar's width
	 * @param columns the columns on screen
	 */
	public static void draw(GuiGraphicsExtractor graphics, int x, int y, int w, Columns columns) {
		if (columns.shown >= columns.total) {
			return;
		}
		graphics.fill(x, y, x + w, y + HEIGHT, TRACK);
		int thumb = Math.max(HEIGHT * 2, w * columns.shown / columns.total);
		int at = x + (w - thumb) * columns.scroll / (columns.total - columns.shown);
		graphics.fill(at, y, at + thumb, y + HEIGHT, THUMB);
	}
}
