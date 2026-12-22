package com.ravecraft.mod.core.ui;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * How the screens write numbers: the decimal mark follows the game's language, not the computer's ({@code 2,5} in
 * French, {@code 2.5} in English), with no grouping of thousands, and frequencies in Hz below 1000, in kHz from 1000.
 */
public final class NumberText {
	private static final double KILO = 1000;
	private static final int FREQUENCY_DIGITS = 1;

	private NumberText() {
	}

	/**
	 * A number with at most {@code digits} decimals, the trailing zeros dropped.
	 *
	 * @param value the number
	 * @param digits the most decimals shown
	 * @param language the game's language, such as {@code fr_fr}
	 * @return the number written in that language
	 */
	public static String decimal(double value, int digits, String language) {
		return format(language, 0, digits).format(value);
	}

	/**
	 * A number with exactly {@code digits} decimals.
	 *
	 * @param value the number
	 * @param digits the decimals shown
	 * @param language the game's language, such as {@code fr_fr}
	 * @return the number written in that language
	 */
	public static String fixed(double value, int digits, String language) {
		return format(language, digits, digits).format(value);
	}

	/**
	 * A frequency and its unit: {@code 80 Hz} below 1000, {@code 1,2 kHz} or {@code 12 kHz} from 1000.
	 *
	 * @param hz the frequency in hertz
	 * @param language the game's language, such as {@code fr_fr}
	 * @return the frequency written in that language
	 */
	public static String frequency(double hz, String language) {
		return hz < KILO ? decimal(hz, FREQUENCY_DIGITS, language) + " Hz"
				: decimal(hz / KILO, FREQUENCY_DIGITS, language) + " kHz";
	}

	private static DecimalFormat format(String language, int least, int most) {
		DecimalFormat format = new DecimalFormat("0",
				DecimalFormatSymbols.getInstance(Locale.forLanguageTag(language.replace('_', '-'))));
		format.setMinimumFractionDigits(least);
		format.setMaximumFractionDigits(most);
		format.setRoundingMode(RoundingMode.HALF_UP);
		return format;
	}
}
