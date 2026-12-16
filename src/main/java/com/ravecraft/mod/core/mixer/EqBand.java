package com.ravecraft.mod.core.mixer;

/**
 * A band of a parametric equalizer.
 *
 * @param hz its frequency, from {@link #MIN_HZ} to {@link #MAX_HZ}
 * @param gainDb its gain, from -{@link VoieSettings#MAX_EQ} to {@link VoieSettings#MAX_EQ}
 * @param qHundredths its Q, in hundredths: the higher, the narrower
 * @param shelf whether it lifts everything past its frequency, instead of a bell around it
 */
public record EqBand(int hz, int gainDb, int qHundredths, boolean shelf) {
	/** The lowest frequency, in hertz. */
	public static final int MIN_HZ = 20;
	/** The highest frequency, in hertz. */
	public static final int MAX_HZ = 20_000;
	/** The widest band, a Q of 0.3. */
	public static final int MIN_Q = 30;
	/** The narrowest band, a Q of 10. */
	public static final int MAX_Q = 1000;
	private static final int FRESH_Q = 70;

	/** Clamps every field. */
	public EqBand {
		hz = Math.clamp(hz, MIN_HZ, MAX_HZ);
		gainDb = Math.clamp(gainDb, -VoieSettings.MAX_EQ, VoieSettings.MAX_EQ);
		qHundredths = Math.clamp(qHundredths, MIN_Q, MAX_Q);
	}

	/**
	 * A flat band, where a fresh equalizer has it.
	 *
	 * @param index its place, from 0 to 3
	 * @return the band
	 */
	public static EqBand fresh(int index) {
		return switch (index) {
			case 0 -> new EqBand(100, 0, FRESH_Q, true);
			case 1 -> new EqBand(400, 0, FRESH_Q, false);
			case 2 -> new EqBand(2000, 0, FRESH_Q, false);
			default -> new EqBand(8000, 0, FRESH_Q, true);
		};
	}

	/**
	 * These settings with another value of the frequency.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EqBand withHz(int value) {
		return new EqBand(value, gainDb, qHundredths, shelf);
	}

	/**
	 * These settings with another value of the gain.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EqBand withGain(int value) {
		return new EqBand(hz, value, qHundredths, shelf);
	}

	/**
	 * These settings with another value of the Q.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EqBand withQ(int value) {
		return new EqBand(hz, gainDb, value, shelf);
	}

	/**
	 * These settings with another value of the shelf switch.
	 *
	 * @param value the new value
	 * @return the new settings
	 */
	public EqBand withShelf(boolean value) {
		return new EqBand(hz, gainDb, qHundredths, value);
	}
}
