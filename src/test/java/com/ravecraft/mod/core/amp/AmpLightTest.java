package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AmpLightTest {
	private static final AmpTrips NONE = AmpTrips.NONE;

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void offAmpIsDarkWhateverItsLoad(int channel) {
		assertEquals(AmpLight.OFF, AmpLight.of(false, NONE.with(channel), channel, LoadState.PROTECTED, true));
		assertEquals(AmpLight.OFF, AmpLight.of(false, NONE, channel, LoadState.CLIPPING, true));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void protectedChannelShowsProtect(int channel) {
		assertEquals(AmpLight.PROTECT, AmpLight.of(true, NONE, channel, LoadState.PROTECTED, true));
		assertEquals(AmpLight.PROTECT, AmpLight.of(true, NONE.with(channel), channel, LoadState.NORMAL, false));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void clippingChannelShowsClip(int channel) {
		assertEquals(AmpLight.CLIP, AmpLight.of(true, NONE, channel, LoadState.CLIPPING, true));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void signalShowsSignal(int channel) {
		assertEquals(AmpLight.SIGNAL, AmpLight.of(true, NONE, channel, LoadState.NORMAL, true));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void nothingIsDark(int channel) {
		assertEquals(AmpLight.OFF, AmpLight.of(true, NONE, channel, LoadState.NORMAL, false));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void theOtherChannelsTripDoesNotShow(int channel) {
		assertEquals(AmpLight.SIGNAL, AmpLight.of(true, NONE.with(1 - channel), channel, LoadState.NORMAL, true));
	}

	@Test
	void onlySignalAndClipSound() {
		assertTrue(AmpLight.SIGNAL.sounds());
		assertTrue(AmpLight.CLIP.sounds());
		assertFalse(AmpLight.OFF.sounds());
		assertFalse(AmpLight.PROTECT.sounds());
	}
}
