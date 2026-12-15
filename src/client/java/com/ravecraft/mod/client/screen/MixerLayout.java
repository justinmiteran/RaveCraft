package com.ravecraft.mod.client.screen;

/**
 * Where things sit in the mixer screen, in pixels: the window's margins, the strips' widths, and the rows of a voie
 * strip from its top. A voie's Aux sends are a grid two wide, so the strip grows with the table's Aux.
 *
 * @param auxRows the rows of Aux sends
 */
record MixerLayout(int auxRows) {
	/** A voie or Aux strip's width. */
	static final int STRIP_W = 32;
	/** From one strip to the next. */
	static final int PITCH = STRIP_W + 2;
	/** The Master strip's width. */
	static final int MASTER_W = 44;
	/** From one knob row to the next. */
	static final int KNOB_PITCH = 14;
	/** A voie fader's height. */
	static final int FADER_H = 60;
	/** The window's frame around the strips. */
	static final int SIDE = 6;
	/** The strips' top, under the title. */
	static final int TOP = 20;
	/** The band under the strips, which holds the scrollbar. */
	static final int BOTTOM = 20;
	/** The gap between the voies and the Aux, and before the Master. */
	static final int GAP = 4;
	/** The voie strip's first rows. */
	static final int GAIN = 14;
	static final int LOW_CUT = 29;
	static final int EQ_HEAD = 43;
	static final int EQ = 52;
	private static final int EQ_BANDS = 3;
	private static final int HEAD = 9;

	/**
	 * The layout of a table with {@code auxes} Aux.
	 *
	 * @param auxes the table's Aux
	 * @return its layout
	 */
	static MixerLayout of(int auxes) {
		return new MixerLayout((auxes + 1) / 2);
	}

	int auxHead() {
		return EQ + EQ_BANDS * KNOB_PITCH + 2;
	}

	int aux() {
		return auxHead() + HEAD;
	}

	/** The place kept for the reverb send, which comes with the effects. */
	int fxHead() {
		return aux() + auxRows * KNOB_PITCH + 1;
	}

	int balance() {
		return fxHead() + HEAD + KNOB_PITCH + 3;
	}

	int mute() {
		return balance() + KNOB_PITCH + 2;
	}

	int fader() {
		return mute() + KNOB_PITCH;
	}

	int db() {
		return fader() + FADER_H + 2;
	}

	/** A strip's height. */
	int height() {
		return db() + 11;
	}

	/** An Aux strip's height: half a voie's, two to a column. */
	int half() {
		return (height() - 2) / 2;
	}
}
