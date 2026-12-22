package com.ravecraft.mod.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NumberTextTest {
	private static final String FRENCH = "fr_fr";
	private static final String ENGLISH = "en_us";

	@Test
	void frenchWritesAComma() {
		assertEquals("2,5", NumberText.decimal(2.5, 1, FRENCH));
	}

	@Test
	void englishWritesAPoint() {
		assertEquals("2.5", NumberText.decimal(2.5, 1, ENGLISH));
	}

	@Test
	void decimalDropsTrailingZeros() {
		assertEquals("4", NumberText.decimal(4.0, 1, ENGLISH));
	}

	@Test
	void fixedKeepsItsDecimals() {
		assertEquals("0,70", NumberText.fixed(0.7, 2, FRENCH));
	}

	@Test
	void fixedRoundsHalfUp() {
		assertEquals("1.3", NumberText.fixed(1.25, 1, ENGLISH));
	}

	@Test
	void noThousandsGrouping() {
		assertEquals("20000", NumberText.decimal(20_000, 1, FRENCH));
	}

	@Test
	void lowFrequencyInHertz() {
		assertEquals("80 Hz", NumberText.frequency(80, FRENCH));
	}

	@Test
	void frequencyFromAThousandInKilohertz() {
		assertEquals("1 kHz", NumberText.frequency(1000, ENGLISH));
	}

	@Test
	void kilohertzFollowTheLanguage() {
		assertEquals("1,2 kHz", NumberText.frequency(1200, FRENCH));
		assertEquals("1.2 kHz", NumberText.frequency(1200, ENGLISH));
	}

	@Test
	void wholeKilohertzHaveNoDecimals() {
		assertEquals("12 kHz", NumberText.frequency(12_000, FRENCH));
	}

	@Test
	void unknownLanguageWritesAPoint() {
		assertEquals("2.5", NumberText.decimal(2.5, 1, "xx_xx"));
	}
}
