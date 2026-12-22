package com.ravecraft.mod.client.screen;

/**
 * Where things sit in the digital mixer's window, in pixels: from its top left corner, or from its screen's for what is
 * in the screen.
 */
final class DigitalLayout {
	static final int WINDOW_W = 440;
	static final int WINDOW_H = 262;
	/** The buttons of the layers, beside the title. */
	static final int LAYER_X = 152;
	static final int LAYER_Y = 4;
	static final int LAYER_W = 52;
	static final int LAYER_H = 13;
	static final int LAYER_PITCH = 53;
	/** What the title may take before them. */
	static final int TITLE_W = 141;
	/** The dark screen. */
	static final int SCREEN_X = 7;
	static final int SCREEN_Y = 20;
	static final int SCREEN_W = 426;
	static final int SCREEN_H = 88;
	/** The screen's height when the page has no wheels under it. */
	static final int SCREEN_TALL = 126;
	/** The screen's height when it is folded: its head only. */
	static final int SCREEN_FOLDED = 18;
	/** The name of the strip in the screen. */
	static final int NAME_X = 6;
	static final int NAME_Y = 6;
	/** The tabs, after the name. */
	static final int TABS_X = 59;
	static final int TABS_Y = 3;
	/** The arrow that folds the screen. */
	static final int FOLD_X = 411;
	static final int FOLD_Y = 4;
	/** The glass that holds a page's curve or bars, in the screen. */
	static final int GLASS_X = 4;
	static final int GLASS_Y = 18;
	static final int GLASS_W = 418;
	static final int GLASS_H = 67;
	/** The wheels' panel, from the screen's top. */
	static final int WHEELS_Y = 90;
	static final int WHEELS_H = 36;
	/** The strips. */
	static final int BANK_X = 7;
	static final int BANK_SHOWN = 11;
	static final int BANK_W = BANK_SHOWN * MixerLayout.PITCH - 2;
	static final int MASTER_X = 389;
	/** The scrollbar, under the strips. */
	static final int BAR_Y = 252;
	private static final int BANK_Y = 148;
	private static final int FOLDED_BANK_Y = 40;
	private static final int BOTTOM = 255;
	/** What the strips leave to the scrollbar. */
	private static final int BAR_ROOM = 5;

	private DigitalLayout() {
	}

	/** The strips' top, higher when the screen is folded. */
	static int bankY(boolean folded) {
		return folded ? FOLDED_BANK_Y : BANK_Y;
	}

	/** The strips' height, shorter over a scrollbar. */
	static int bankH(boolean folded, boolean scrolls) {
		return masterH(folded) - (scrolls ? BAR_ROOM : 0);
	}

	/** The Master strip's height. */
	static int masterH(boolean folded) {
		return BOTTOM - bankY(folded);
	}
}
