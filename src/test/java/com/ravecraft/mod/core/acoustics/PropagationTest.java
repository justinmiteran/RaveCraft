package com.ravecraft.mod.core.acoustics;

import static com.ravecraft.mod.core.acoustics.DeviceProfile.PORTABLE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PropagationTest {
	private static final double EPS = 1e-9;
	/** Relative tolerance for "sounds as before": the portable is 98.01 dB against the 98 dB reference. */
	private static final double PORTABLE_TOLERANCE = 2e-3;

	@Test
	void partyReachesAboutNinetySixBlocks() {
		double range = Propagation.range(AcousticSettings.DEFAULT, DeviceProfile.PARTY, 1.0);
		assertTrue(range >= 90 && range <= 100, "range " + range);
	}

	@Test
	void inverseDistanceLaw() {
		assertEquals(0.5, Propagation.distanceGain(1, 2), EPS);
		assertEquals(0.25, Propagation.distanceGain(1, 4), EPS);
	}

	@Test
	void fullGainInsideOneBlock() {
		assertEquals(1, Propagation.distanceGain(1, 0.3), EPS);
		assertEquals(1, Propagation.distanceGain(2, 0.0), EPS);
	}

	@Test
	void rolloffExponent() {
		assertEquals(0.5, Propagation.distanceGain(0.5, 4), EPS);
		assertEquals(0.25, Propagation.distanceGain(2, 2), EPS);
	}

	/** 20 W at 85 dB/W/m is 98 dB at 1 m; down to the 68 dB threshold that is 30 dB, so 10^1.5 blocks. */
	private static final double PORTABLE_RANGE = Math.pow(10, (85 + 10 * Math.log10(20) - 68) / 20);
	private static final AcousticSettings S = AcousticSettings.DEFAULT;

	private static AcousticSettings with(double rolloff, double thresholdDb, double maxRange) {
		return new AcousticSettings(rolloff, S.fadeFraction(), thresholdDb, maxRange, S.referenceLevelDb(), S.profiles(), S.occlusion(), S.reverb(),
				S.cables());
	}

	@Test
	void levelAtOneMetreFromPowerAndSensitivity() {
		assertEquals(85 + 10 * Math.log10(20), Propagation.levelAt1m(PORTABLE), EPS);
		assertEquals(94, Propagation.levelAt1m(new DeviceProfile(1, 94, -6, 150)), EPS);
	}

	@Test
	void portableCarriesAboutThirtyTwoBlocks() {
		assertEquals(31.66, Propagation.range(S, PORTABLE, 1), 0.01);
	}

	@Test
	void rangeScalesWithVolume() {
		assertEquals(PORTABLE_RANGE / 2, Propagation.range(S, PORTABLE, 0.5), 1e-6);
		assertEquals(0, Propagation.range(S, PORTABLE, 0), EPS);
	}

	@Test
	void fourTimesThePowerDoublesTheRange() {
		DeviceProfile loud = new DeviceProfile(80, 85, -6, 150);
		assertEquals(2 * PORTABLE_RANGE, Propagation.range(S, loud, 1), 1e-6);
	}

	@Test
	void softerRolloffCarriesFurther() {
		double base = Propagation.range(with(1, 80, 512), PORTABLE, 1);
		assertEquals(base * base, Propagation.range(with(0.5, 80, 512), PORTABLE, 1), 1e-6);
	}

	@Test
	void rangeIsCapped() {
		DeviceProfile festival = new DeviceProfile(8000, 100, 0, 40);
		assertEquals(256, Propagation.range(S, festival, 1), EPS);
		assertEquals(100, Propagation.range(with(1, 68, 100), festival, 1), EPS);
	}

	@Test
	void fadeStartsAtEightyPercent() {
		assertEquals(1, Propagation.fade(25.6, 32, 0.2), EPS);
		assertEquals(1, Propagation.fade(20, 32, 0.2), EPS);
		assertEquals(0.5, Propagation.fade(28.8, 32, 0.2), 1e-6);
		assertEquals(0, Propagation.fade(32, 32, 0.2), EPS);
		assertEquals(0, Propagation.fade(40, 32, 0.2), EPS);
	}

	@Test
	void gainZeroBeyondRangeAndAtVolumeZero() {
		assertEquals(0, Propagation.gain(S, PORTABLE, 1, 32, 1), EPS);
		assertEquals(0, Propagation.gain(S, PORTABLE, 0, 0.5, 1), EPS);
	}

	@Test
	void gainCombinesVolumeAndDistance() {
		// The portable's level is 98.01 dB against the 98 dB reference, hence the relative tolerance.
		assertEquals(0.125, Propagation.gain(S, PORTABLE, 0.5, 4, 1), 0.125 * PORTABLE_TOLERANCE);
	}

	@Test
	void airAbsorption() {
		assertEquals(1, Propagation.highFrequencyGain(0.05, 0), EPS);
		assertEquals(-1.6, 20 * Math.log10(Propagation.highFrequencyGain(0.05, 32)), EPS);
		assertEquals(0.05, Propagation.highFrequencyGain(1, 1000), EPS);
	}

	@Test
	void relayRadius() {
		assertEquals(PORTABLE_RANGE + 8, Propagation.relayRadius(S, PORTABLE, 1), 1e-6);
		assertEquals(PORTABLE_RANGE / 2 + 8, Propagation.relayRadius(S, PORTABLE, 0.5), 1e-6);
	}

	@Test
	void relayRadiusIsZeroAtVolumeZero() {
		assertEquals(0, Propagation.relayRadius(S, PORTABLE, 0), EPS);
	}

	@Test
	void gainUsesTheDirectionGain() {
		double front = Propagation.gain(S, DeviceProfile.PARTY, 1, 4, 1);
		assertEquals(front * 0.25, Propagation.gain(S, DeviceProfile.PARTY, 1, 4, 0.25), EPS);
	}

	private static double gainAt(DeviceProfile profile, double volume, double distance) {
		return Propagation.gain(S, profile, volume, 1, distance, 1);
	}

	@ParameterizedTest
	@CsvSource({
		"PORTABLE, 1.0, 0.20, 0.05, -1",
		"PARTY, 3.1, 0.62, 0.15, 0.052",
		"RUBBER_TOP, 4.9, 0.98, 0.24, 0.081",
		"RUBBER_SUB, 5.5, 1.00, 0.27, 0.091",
		"MOLDED_TOP, 5.6, 1.00, 0.28, 0.094",
		"MOLDED_SUB, 4.7, 0.94, 0.24, 0.078"})
	void matchesTheTableOfSection8(SpeakerKind kind, double full, double at5, double at20, double at60) {
		DeviceProfile profile = DeviceProfiles.DEFAULT.of(kind);
		assertEquals(full, Propagation.force(S, profile, 1), 0.06);
		assertEquals(at5, gainAt(profile, 1, 5), 0.006);
		assertEquals(at20, gainAt(profile, 1, 20), 0.006);
		if (at60 < 0) {
			assertEquals(0, gainAt(profile, 1, 60));
		} else {
			assertEquals(at60, gainAt(profile, 1, 60), 0.006);
		}
	}

	@Test
	void neverGoesAboveOne() {
		DeviceProfile sub = DeviceProfiles.DEFAULT.of(SpeakerKind.RUBBER_SUB);
		assertEquals(1, Propagation.gain(S, sub, 1, 1, 0.5, 1));
		assertEquals(1, Propagation.gain(S, sub, 1, 1, 2, 1));
	}

	@Test
	void thePortableSoundsAsBefore() {
		for (double volume : new double[] {1, 0.4}) {
			for (double distance : new double[] {0.5, 1, 3, 10, 30}) {
				double expected = volume * Propagation.distanceGain(S.rolloff(), distance)
						* Propagation.fade(distance, Propagation.range(S, PORTABLE, volume), S.fadeFraction());
				assertEquals(expected, gainAt(PORTABLE, volume, distance), expected * PORTABLE_TOLERANCE);
			}
		}
	}

	@Test
	void eightTopsMatchTheExampleOfSection9() {
		DeviceProfile top = DeviceProfiles.DEFAULT.of(SpeakerKind.RUBBER_TOP);
		assertEquals(120.8, Propagation.levelAt1m(top, 8), 0.05);
		assertEquals(256, Propagation.range(S, top, 1, 8), EPS);
		assertEquals(13.8, Propagation.force(S, top, 8), 0.05);
		assertEquals(0.69, Propagation.gain(S, top, 1, 8, 20, 1), 0.006);
	}

	@Test
	void relayRadiusGrowsWithTheGroup() {
		DeviceProfile top = DeviceProfiles.DEFAULT.of(SpeakerKind.RUBBER_TOP);
		assertEquals(217.9 + 8, Propagation.relayRadius(S, top, 1, 2), 0.5);
		assertEquals(154 + 8, Propagation.relayRadius(S, top, 1, 1), 0.5);
	}
}
