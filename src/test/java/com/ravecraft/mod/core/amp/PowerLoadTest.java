package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class PowerLoadTest {
	@Test
	void twoTopsFitACompactAmp() {
		assertEquals(LoadState.NORMAL, PowerLoad.of(300, 400, false).state());
	}

	@Test
	void threeTopsClip() {
		assertEquals(LoadState.CLIPPING, PowerLoad.of(450, 400, false).state());
	}

	@Test
	void minusOneDecibelFitsThreeTops() {
		assertEquals(LoadState.NORMAL, PowerLoad.of(3 * PowerLoad.demand(150, -1), 400, false).state());
	}

	@Test
	void gainOffDemandsNothing() {
		assertEquals(0, PowerLoad.demand(150, Double.NEGATIVE_INFINITY));
	}

	@Test
	void minusThreeDecibelsHalvesTheDemand() {
		assertEquals(75.0, PowerLoad.demand(150, -3), 0.5);
	}

	@Test
	void noPowerIsNoLoad() {
		assertSame(ChannelLoad.NONE, PowerLoad.of(900, 0, false));
	}

	@Test
	void trippedDemandsNothing() {
		ChannelLoad load = PowerLoad.of(900, 400, true);
		assertEquals(LoadState.PROTECTED, load.state());
		assertEquals(0, load.ratio());
	}

	@Test
	void exactlyTheClipRatioIsStillNormal() {
		assertEquals(LoadState.NORMAL, PowerLoad.of(400, 400, false).state());
	}

	@Test
	void stateIdsAreLowercase() {
		assertEquals("protected", LoadState.PROTECTED.id());
	}
}
