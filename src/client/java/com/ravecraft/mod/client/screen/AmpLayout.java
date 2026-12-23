package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.core.amp.AmpModel;

/**
 * Where the amplifier screen puts its panels, from its model: the channel strips, then one mode column per pair. Two
 * channels give the touring amp's 176 px window.
 *
 * @param model the amplifier's model
 * @param stripsX the strips panel's left edge, in the window
 */
record AmpLayout(AmpModel model, int stripsX) {
	/** A mode column's width. */
	static final int COLUMN_W = 66;
	/** The power and sockets buttons' size. */
	static final int POWER_SIZE = 15;
	/** The power button's left edge, from the window's right edge. */
	private static final int POWER_INSET = 20;
	/** The strips panel's width beyond its channels. */
	private static final int STRIPS_PAD = 4;
	/** The room between two panels, and right of the last one. */
	private static final int GAP = 4;
	private static final int MARGIN = 7;

	/** The strips panel's width. */
	int stripsWidth() {
		return model.channels() * AmpPanel.CHANNEL_W + STRIPS_PAD;
	}

	/** The left edge of a pair's mode column, in the window. */
	int columnX(int pair) {
		return stripsX + stripsWidth() + GAP + pair * (COLUMN_W + GAP);
	}

	/** The window's width. */
	int windowWidth() {
		return columnX(model.pairs()) - GAP + MARGIN;
	}

	/** The power button's left edge, in the window. */
	int powerX() {
		return windowWidth() - POWER_INSET;
	}

	/** The sockets button's left edge, in the window. */
	int socketsX() {
		return powerX() - POWER_SIZE - 2;
	}
}
