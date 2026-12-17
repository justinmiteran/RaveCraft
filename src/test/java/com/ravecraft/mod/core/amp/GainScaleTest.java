package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GainScaleTest {
	@Test
	void theMeterStaysDarkWithoutSignalOrWithTheChannelOff() {
		assertEquals(0, GainScale.litSegments(0, false, 1.0, 20));
		assertEquals(0, GainScale.litSegments(AmpSettings.GAIN_OFF, true, 1.0, 20));
	}

	@Test
	void theMeterFollowsTheWaveAndTheGain() {
		assertEquals(20, GainScale.litSegments(0, true, 1.0, 20));
		assertEquals(10, GainScale.litSegments(0, true, 0.5, 20));
		assertEquals(1, GainScale.litSegments(0, true, 0.0, 20), "a signal always lights the first segment");
		assertEquals(true, GainScale.litSegments(-20, true, 1.0, 20) < GainScale.litSegments(-6, true, 1.0, 20));
	}

	@Test
	void eachOutputChannelIsFedByTheInputItsModeRoutesToIt() {
		assertEquals(true, GainScale.fed(AmpMode.STEREO, 1, false, true));
		assertEquals(false, GainScale.fed(AmpMode.STEREO, 1, true, false));
		assertEquals(true, GainScale.fed(AmpMode.PARALLEL, 1, true, false));
		assertEquals(false, GainScale.fed(AmpMode.PARALLEL, 0, false, true));
		assertEquals(true, GainScale.fed(AmpMode.BRIDGED, 0, true, false));
		assertEquals(false, GainScale.fed(AmpMode.BRIDGED, 1, true, true));
	}
}
