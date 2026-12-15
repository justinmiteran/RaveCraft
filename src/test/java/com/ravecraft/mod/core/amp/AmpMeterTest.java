package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AmpMeterTest {
	private static final int SEGMENTS = 20;
	private static final int RED_FROM = 19;

	private static int lit(ChannelLoad load, int gain, double wave) {
		return AmpMeter.litSegments(load, gain, true, wave, SEGMENTS, RED_FROM);
	}

	private static ChannelLoad load(double demand) {
		return new ChannelLoad(demand, 400, demand > 400 ? LoadState.CLIPPING : LoadState.NORMAL);
	}

	@Test
	void noSignalOrChannelOffLightsNothing() {
		assertEquals(0, AmpMeter.litSegments(load(800), 0, false, 1.0, SEGMENTS, RED_FROM));
		assertEquals(0, lit(load(800), AmpSettings.GAIN_OFF, 1.0));
	}

	@Test
	void withinPowerTheRedStaysDarkWhateverTheGain() {
		assertTrue(lit(load(400), 0, 1.0) < RED_FROM);
		assertTrue(lit(load(399), AmpSettings.MAX_GAIN, 1.0) < RED_FROM);
	}

	@Test
	void theMeterRisesWithTheLoadNotTheGain() {
		assertTrue(lit(load(100), 0, 1.0) < lit(load(300), -20, 1.0));
	}

	@Test
	void aClippingChannelLightsTheRedEvenAtLowGain() {
		assertEquals(SEGMENTS, lit(load(800), -30, 0.75));
	}

	@Test
	void anOverloadedChannelLeavesTheRedWhenTheMusicIsQuiet() {
		assertTrue(lit(load(800), 0, 0.25) < RED_FROM);
	}

	@Test
	void aSilentPassageLightsOneSegment() {
		assertEquals(1, lit(load(400), 0, 0));
		assertEquals(1, lit(load(800), 0, 0));
	}

	@Test
	void aProtectedChannelIsSilent() {
		assertEquals(0, lit(new ChannelLoad(800, 400, LoadState.PROTECTED), 0, 1.0));
	}

	@Test
	void withoutAKnownLoadTheGainDrivesTheMeter() {
		assertEquals(GainScale.litSegments(-6, true, 0.8, SEGMENTS), lit(ChannelLoad.NONE, -6, 0.8));
	}
}
