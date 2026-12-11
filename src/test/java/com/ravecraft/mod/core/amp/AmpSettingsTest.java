package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class AmpSettingsTest {
	@Test
	void gainsAreClamped() {
		assertEquals(AmpSettings.GAIN_OFF, new AmpSettings(true, AmpMode.STEREO, -99, 0).gainA());
		assertEquals(0, new AmpSettings(true, AmpMode.STEREO, 0, 12).gainB());
	}

	@Test
	void offIsSilent() {
		assertEquals(Double.NEGATIVE_INFINITY, AmpSettings.decibels(AmpSettings.GAIN_OFF));
		assertEquals(-30.0, AmpSettings.decibels(-30));
	}

	@Test
	void bridgedDoublesTheWatts() {
		assertEquals(2000, AmpModel.TOURING.bridgedWatts());
		assertEquals(800, AmpModel.COMPACT.bridgedWatts());
	}

	@Test
	void theDefaultIsOnStereoAtFullGain() {
		assertEquals(new AmpSettings(true, AmpMode.STEREO, 0, 0), AmpSettings.DEFAULT);
	}

	@Test
	void withersChangeOneField() {
		AmpSettings changed = AmpSettings.DEFAULT.withOn(false).withMode(AmpMode.BRIDGED).withGainA(-6).withGainB(-12);
		assertFalse(changed.on());
		assertEquals(new AmpSettings(false, AmpMode.BRIDGED, -6, -12), changed);
	}
}
