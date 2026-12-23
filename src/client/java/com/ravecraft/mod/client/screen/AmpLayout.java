package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.core.amp.AmpModel;

/**
 * Where the amplifier screen puts its panels, from its model: the channel strips, then the mode columns. A two-channel
 * amp has its one column beside the strips, in the touring amp's 176 px window; an amp with more pairs has narrower
 * strips and its pairs stacked in one column, each pair's routing over its switch.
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
	/** A channel strip's width once the pairs are stacked: room for its fader, meter, LED and gain. */
	private static final int NARROW_CHANNEL_W = 36;
	/** The room between two panels, and right of the last one. */
	private static final int GAP = 4;
	private static final int MARGIN = 7;

	/** Whether the pairs are stacked in one column. */
	boolean stacked() {
		return model.pairs() > 1;
	}

	/** A channel strip's width. */
	int channelW() {
		return stacked() ? NARROW_CHANNEL_W : AmpPanel.CHANNEL_W;
	}

	/** The strips panel's width. */
	int stripsWidth() {
		return model.channels() * channelW() + STRIPS_PAD;
	}

	/** The left edge of a pair's mode column, in the window. */
	int columnX(int pair) {
		return stripsX + stripsWidth() + GAP + (stacked() ? 0 : pair * (COLUMN_W + GAP));
	}

	/**
	 * The top of a stacked pair's panel, the pairs sharing the strips panel's height.
	 *
	 * @param pair the pair
	 * @param stripsY the strips panel's top
	 * @param stripsH the strips panel's height
	 * @return its top
	 */
	int pairY(int pair, int stripsY, int stripsH) {
		return stripsY + pair * (pairH(stripsH) + GAP);
	}

	/** A stacked pair's panel's height. */
	int pairH(int stripsH) {
		return (stripsH - (model.pairs() - 1) * GAP) / model.pairs();
	}

	/** The window's width. */
	int windowWidth() {
		return columnX(model.pairs() - 1) + COLUMN_W + MARGIN;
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
