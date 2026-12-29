package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class RadiationPatternTest {
	private static final RadiationPattern PARTY = RadiationPattern.of(Cabinets.of(SpeakerKind.PARTY));
	private static final RadiationPattern PORTABLE = RadiationPattern.of(Cabinets.of(SpeakerKind.PORTABLE));

	@ParameterizedTest
	@CsvSource({"0, 0, 0, 0", "30, -0.3, -1.3, -2.9", "60, -1.2, -4.0, -7.6", "90, -2.6, -7.6, -12.6",
			"120, -3.5, -11.9, -20.8", "150, -2.8, -15.8, -29.5", "180, -2.2, -11.8, -27.5"})
	void partyMatchesTheReference(double azimuth, double low, double mid, double high) {
		for (double side : new double[] {azimuth, -azimuth}) {
			BandGains gains = PARTY.at(side, 0);
			assertDb(low, gains.low());
			assertDb(mid, gains.mid());
			assertDb(high, gains.high());
		}
	}

	@Test
	void portableIsTheSameAllAround() {
		for (int azimuth = 0; azimuth < 360; azimuth += 5) {
			BandGains gains = PORTABLE.at(azimuth, 0);
			assertEquals(0, Decibels.fromAmplitude(gains.low()), 3);
			assertEquals(0, Decibels.fromAmplitude(gains.mid()), 3);
			assertEquals(0, Decibels.fromAmplitude(gains.high()), 3);
		}
	}

	@Test
	void aRowOfSubsDirectsTheBass() {
		double single = row(1).at(90, 0).low();
		double four = row(4).at(90, 0).low();
		assertEquals(-2.8, Decibels.fromAmplitude(single), 0.5);
		assertEquals(-15.8, Decibels.fromAmplitude(four), 1.5);
	}

	@Test
	void turnedDriversTurnThePattern() {
		Driver driver = new Driver(90, 0, 0, 0, 0, 0.13, 0, 0);
		RadiationPattern pattern = RadiationPattern.of(new Cabinet(0.75, 1, 0.62, List.of(driver)));
		assertTrue(pattern.at(90, 0).high() > 10 * pattern.at(-90, 0).high());
	}

	@Test
	void isContinuousAroundAndAtThePoles() {
		assertEquals(PARTY.at(0, 10), PARTY.at(360, 10));
		assertEquals(PARTY.at(-90, 10), PARTY.at(270, 10));
		assertEquals(PARTY.at(0, 90), PARTY.at(137, 90));
		assertEquals(PARTY.at(359.99, 0).mid(), PARTY.at(0.01, 0).mid(), 1e-3);
		assertEquals(PARTY.at(12, 89.99).mid(), PARTY.at(200, 89.99).mid(), 1e-2);
	}

	@Test
	void neverFallsUnderTheFloor() {
		Driver front = new Driver(0, 0, 0, 0, 0, 1, 0, 0);
		RadiationPattern huge = RadiationPattern.of(new Cabinet(4, 4, 4, List.of(front)));
		assertEquals(-48, Decibels.fromAmplitude(huge.at(150, 0).high()), 1e-6);
	}

	@Test
	void onlyThePartySpeakerHasADirection() {
		assertFalse(PARTY.omni());
		assertTrue(PORTABLE.omni());
		assertTrue(RadiationPattern.FLAT.omni());
	}

	@Test
	void refusesACabinetThatMakesNoSound() {
		Cabinet mute = new Cabinet(1, 1, 1, List.of());
		assertThrows(IllegalArgumentException.class, () -> RadiationPattern.of(mute));
	}

	@Test
	void aroundIsTheMeanPower() {
		assertEquals(-1.8, Decibels.fromAmplitude(PARTY.around().low()), 0.5);
		assertEquals(-4.9, Decibels.fromAmplitude(PARTY.around().mid()), 0.5);
		assertEquals(-6.8, Decibels.fromAmplitude(PARTY.around().high()), 0.5);
		assertEquals(BandGains.FLAT, RadiationPattern.FLAT.around());
	}

	/** {@code count} 46 cm subs side by side, one block apart. */
	private static RadiationPattern row(int count) {
		List<Driver> drivers = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			drivers.add(new Driver(0, 0, i - (count - 1) / 2.0, 0, 0, 0.2, 0, 0));
		}
		return RadiationPattern.of(new Cabinet(0.7, 0.9, 0.8, drivers));
	}

	/** ±0.5 dB, ±1.5 dB under −20 dB. */
	private static void assertDb(double expected, double gain) {
		assertEquals(expected, Decibels.fromAmplitude(gain), expected < -20 ? 1.5 : 0.5);
	}

	@ParameterizedTest
	@EnumSource(value = SpeakerKind.class, names = {"RUBBER_SUB", "MOLDED_SUB", "FESTIVAL_SUB", "RAVE_SUB"})
	void aSubTakesItsBassPatternInTheBandsItDoesNotPlay(SpeakerKind kind) {
		RadiationPattern pattern = RadiationPattern.of(Cabinets.of(kind));
		for (int azimuth = 0; azimuth < 360; azimuth += 30) {
			BandGains gains = pattern.at(azimuth, 0);
			assertEquals(gains.low(), gains.mid(), 1e-12);
			assertEquals(gains.low(), gains.high(), 1e-12);
		}
	}

	@ParameterizedTest
	@EnumSource(SpeakerKind.class)
	void everySpeakerIsFiniteAndWholeOnItsAxis(SpeakerKind kind) {
		BandGains gains = RadiationPattern.of(Cabinets.of(kind)).at(0, 0);
		assertEquals(1, gains.low(), 1e-9);
		assertEquals(1, gains.mid(), 1e-9);
		assertEquals(1, gains.high(), 1e-9);
	}

	@Test
	void theLineArrayBlockIsWiderAcrossThanUpAndDownInTheMids() {
		RadiationPattern block = RadiationPattern.of(Cabinets.of(SpeakerKind.LINE_ARRAY));
		assertTrue(block.at(30, 0).mid() > block.at(0, -30).mid());
	}

	@Test
	void theMoldedTopIsNarrowerThanTheRubberOne() {
		double molded = RadiationPattern.of(Cabinets.of(SpeakerKind.MOLDED_TOP)).at(60, 0).high();
		double rubber = RadiationPattern.of(Cabinets.of(SpeakerKind.RUBBER_TOP)).at(60, 0).high();
		assertTrue(molded < rubber);
	}

	@Test
	void twoTouchingSubsGainSixDecibelsInTheLows() {
		double total = Decibels.fromAmplitude(group(SpeakerKind.RUBBER_SUB, 2).at(0, 0).low()) + 10 * Math.log10(2);
		assertEquals(6, total, 1);
	}

	@Test
	void twoTouchingTopsGainTwoToFourDecibelsInTheHighs() {
		double total = Decibels.fromAmplitude(group(SpeakerKind.RUBBER_TOP, 2).at(0, 0).high()) + 10 * Math.log10(2);
		assertTrue(total >= 2 && total <= 4, () -> "highs gain " + total + " dB");
	}

	@Test
	void aGroupOfOneIsTheSpeakerItself() {
		Cabinet single = Cabinets.of(SpeakerKind.RUBBER_TOP);
		RadiationPattern group = RadiationPattern.ofGroup(single, List.of(single), single);
		RadiationPattern alone = RadiationPattern.of(single);
		for (double[] direction : new double[][] {{0, 0}, {45, 0}, {135, -20}, {-90, 30}, {180, 60}}) {
			BandGains a = group.at(direction[0], direction[1]);
			BandGains b = alone.at(direction[0], direction[1]);
			assertEquals(b.low(), a.low(), 1e-9);
			assertEquals(b.mid(), a.mid(), 1e-9);
			assertEquals(b.high(), a.high(), 1e-9);
		}
	}

	@Test
	void aRowOfEightTopsComputesInTime() {
		RadiationPattern pattern =
				assertTimeoutPreemptively(Duration.ofSeconds(30), () -> group(SpeakerKind.RUBBER_TOP, 8));
		assertTrue(Double.isFinite(pattern.at(0, 0).high()));
	}

	@Test
	void aRowOfEightTopsAddsUpInPowerInTheHighs() {
		double total = Decibels.fromAmplitude(group(SpeakerKind.RUBBER_TOP, 8).at(0, 0).high()) + 10 * Math.log10(8);
		assertEquals(9.03, total, 0.5);
	}

	/** {@code count} speakers of {@code kind} side by side, all facing north. */
	private static RadiationPattern group(SpeakerKind kind, int count) {
		List<Oriented> speakers = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			speakers.add(new Oriented(new DevicePos(i, 0, 0), 0, -1));
		}
		Cabinet single = Cabinets.of(kind);
		GroupShape shape = GroupShape.of(kind, speakers);
		return RadiationPattern.ofGroup(shape.cabinet(single), shape.members(single), single);
	}

	/** The high is taken over the high band, 4 to 12 kHz, the mid over the mid band, 500 Hz to 2 kHz. */
	@ParameterizedTest
	@ValueSource(ints = {-60, -30, 30, 60})
	void theRaveHighIsNarrowerAcrossThanTheRaveMid(int azimuth) {
		double high = RadiationPattern.of(Cabinets.of(SpeakerKind.RAVE_HIGH)).at(azimuth, 0).high();
		double mid = RadiationPattern.of(Cabinets.of(SpeakerKind.RAVE_MID)).at(azimuth, 0).mid();
		assertTrue(high < mid, () -> "high " + high + ", mid " + mid);
	}
}
