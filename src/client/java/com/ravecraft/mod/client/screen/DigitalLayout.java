package com.ravecraft.mod.client.screen;

/** Where things sit in the digital mixer's window, in pixels from its top left corner. */
final class DigitalLayout {
	static final int WINDOW_W = 360;
	static final int WINDOW_H = 255;
	/** The buttons on the left: the pages of a strip, then the layers. */
	static final int TAB_X = 7;
	static final int TAB_W = 48;
	static final int TAB_H = 13;
	static final int PAGE_TAB_PITCH = 14;
	static final int LAYER_TAB_PITCH = 15;
	/** The panel of the page. */
	static final int PAGE_X = 58;
	static final int PAGE_Y = 20;
	static final int PAGE_W = 295;
	static final int PAGE_H = 98;
	/** The page's title in its panel. */
	static final int PAGE_TITLE = 4;
	/** The strips. */
	static final int BANK_X = PAGE_X;
	static final int BANK_Y = 121;
	static final int BANK_H = 124;
	static final int BANK_SHOWN = 7;
	static final int BANK_W = BANK_SHOWN * MixerLayout.PITCH - 2;
	static final int MASTER_X = 309;
	/** The scrollbar, under the strips. */
	static final int BAR_Y = 248;

	private DigitalLayout() {
	}
}
