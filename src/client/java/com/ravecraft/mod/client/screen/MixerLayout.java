package com.ravecraft.mod.client.screen;

/**
 * Where things sit in the mixer screen, in pixels: the window's margins, the strips' widths, and the rows of a voie
 * strip from its top. A voie's Aux sends are a grid two wide, so the strip grows with the table's Aux; the faders
 * shorten to keep the window inside the screen.
 *
 * @param auxRows the rows of Aux sends
 * @param faderH a voie fader's height
 */
record MixerLayout(int auxRows, int faderH) {
	/** A voie or Aux strip's width. */
	static final int STRIP_W = 32;
	/** From one strip to the next. */
	static final int PITCH = STRIP_W + 2;
	/** The Master strip's width. */
	static final int MASTER_W = 44;
	/** From one knob row to the next. */
	static final int KNOB_PITCH = 14;
	/** A voie fader's height when the screen has room. */
	static final int FADER_H = 60;
	/** The shortest a voie fader gets on a small screen. */
	static final int FADER_MIN = 16;
	/** The window's frame around the strips. */
	static final int SIDE = 6;
	/** The strips' top, under the title. */
	static final int TOP = 20;
	/** The band under the strips, which holds the scrollbar. */
	static final int BOTTOM = 10;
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
	 * The layout of a table with {@code auxes} Aux on a screen {@code screenH} high, its faders as tall as fits.
	 *
	 * @param auxes the table's Aux
	 * @param screenH the screen's height
	 * @return its layout
	 */
	static MixerLayout of(int auxes, int screenH) {
		MixerLayout tall = new MixerLayout((auxes + 1) / 2, FADER_H);
		int over = tall.windowH() - screenH;
		return over <= 0 ? tall : new MixerLayout(tall.auxRows, Math.max(FADER_MIN, FADER_H - over));
	}

	/**
	 * The height under which the window no longer fits, its faders at their shortest.
	 *
	 * @param auxes the table's Aux
	 * @return the least screen height
	 */
	static int leastScreenH(int auxes) {
		return of(auxes, 0).windowH();
	}

	int auxHead() {
		return EQ + EQ_BANDS * KNOB_PITCH + 2;
	}

	int aux() {
		return auxHead() + HEAD;
	}

	/** The head of the reverb send. */
	int fxHead() {
		return aux() + auxRows * KNOB_PITCH + 1;
	}

	/** The reverb send's knob, under its head. */
	int fx() {
		return fxHead() + HEAD;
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
		return fader() + faderH + 2;
	}

	/** A strip's height. */
	int height() {
		return db() + 11;
	}

	/** The whole window's height. */
	int windowH() {
		return TOP + height() + BOTTOM;
	}

	/** An Aux strip's height: half a voie's, two to a column. */
	int half() {
		return (height() - 2) / 2;
	}
}
