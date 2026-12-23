package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AmpModelTest {
	@Test
	void festivalHasFourChannelsOf2500W() {
		assertEquals(4, AmpModel.FESTIVAL.channels());
		assertEquals(2500, AmpModel.FESTIVAL.watts());
		assertEquals(5000, AmpModel.FESTIVAL.bridgedWatts());
		assertEquals(2, AmpModel.FESTIVAL.pairs());
		assertEquals(2, AmpModel.COMPACT.channels());
		assertEquals(2, AmpModel.TOURING.channels());
	}
}
