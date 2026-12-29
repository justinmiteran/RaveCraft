package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

class AmpSettingsTest {
	@Test
	void gainsAreClamped() {
		assertEquals(AmpSettings.GAIN_OFF, new AmpSettings(true, List.of(AmpMode.STEREO), List.of(-99, 0)).gain(0));
		assertEquals(0, new AmpSettings(true, List.of(AmpMode.STEREO), List.of(0, 12)).gain(1));
	}

	@Test
	void padsAndTruncates() {
		AmpSettings padded = new AmpSettings(true, List.of(), List.of(-5));
		assertEquals(AmpMode.STEREO, padded.mode(1));
		assertEquals(-5, padded.gain(0));
		assertEquals(AmpSettings.MAX_GAIN, padded.gain(3));
		AmpSettings cut = new AmpSettings(true, List.of(), List.of(-1, -2, -3, -4, -5, -6));
		assertEquals(AmpSettings.MAX_CHANNELS, cut.gains().size());
		assertEquals(AmpSettings.MAX_PAIRS, cut.modes().size());
	}

	@Test
	void offIsSilent() {
		assertEquals(Double.NEGATIVE_INFINITY, AmpSettings.decibels(AmpSettings.GAIN_OFF));
		assertEquals(-30.0, AmpSettings.decibels(-30));
	}

	@Test
	void theDefaultIsOnStereoAtFullGain() {
		assertEquals(new AmpSettings(true, List.of(AmpMode.STEREO), List.of(0, 0)), AmpSettings.DEFAULT);
	}

	@Test
	void withersChangeOneField() {
		AmpSettings changed = AmpSettings.DEFAULT.withOn(false).withMode(1, AmpMode.BRIDGED).withGain(0, -6).withGain(3, -12);
		assertFalse(changed.on());
		assertEquals(new AmpSettings(false, List.of(AmpMode.STEREO, AmpMode.BRIDGED), List.of(-6, 0, 0, -12)), changed);
	}

	@Test
	void aTwoChannelAmpKeepsOnlyItsOwnPairAndChannels() {
		AmpSettings forged = new AmpSettings(false, List.of(AmpMode.PARALLEL, AmpMode.BRIDGED), List.of(-1, -2, -3, -4));
		assertEquals(new AmpSettings(false, List.of(AmpMode.PARALLEL), List.of(-1, -2)), forged.within(AmpModel.COMPACT));
		assertEquals(forged, forged.within(AmpModel.FESTIVAL));
	}
}
