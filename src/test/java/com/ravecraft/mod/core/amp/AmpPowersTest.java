package com.ravecraft.mod.core.amp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AmpPowersTest {
	@Test
	void defaultsAreTheModelWatts() {
		assertEquals(400, AmpPowers.DEFAULT.watts(AmpModel.COMPACT));
		assertEquals(2500, AmpPowers.DEFAULT.watts(AmpModel.FESTIVAL));
		assertEquals(2000, AmpPowers.DEFAULT.bridgedWatts(AmpModel.TOURING));
	}

	@Test
	void clampsAndFillsMissing() {
		AmpPowers powers = new AmpPowers(Map.of(AmpModel.COMPACT, -5.0));
		assertEquals(0.1, powers.watts(AmpModel.COMPACT));
		assertEquals(1000, powers.watts(AmpModel.TOURING));
		assertEquals(100_000, new AmpPowers(Map.of(AmpModel.FESTIVAL, 1e9)).watts(AmpModel.FESTIVAL));
		assertEquals(0.1, new AmpPowers(Map.of(AmpModel.FESTIVAL, Double.NaN)).watts(AmpModel.FESTIVAL));
	}
}
