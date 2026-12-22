package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.dsp.Limiter;
import org.junit.jupiter.api.Test;

class LevelCurveTest {
	private static final double CLOSE = 1e-9;

	@Test
	void theGateDropsWhatIsUnderIt() {
		Gate gate = new Gate(true, -40, 40);
		assertEquals(-90, LevelCurve.gate(gate, -50), CLOSE);
		assertEquals(-30, LevelCurve.gate(gate, -30), CLOSE);
		assertEquals(-50, LevelCurve.gate(gate.withOn(false), -50), CLOSE);
	}

	@Test
	void theCompressorBends() {
		Compressor comp = Compressor.DEFAULT.withOn(true).withThreshold(-20).withRatio(40).withMakeup(3);
		assertEquals(-12, LevelCurve.comp(comp, 0), CLOSE);
		assertEquals(-27, LevelCurve.comp(comp, -30), CLOSE);
		assertEquals(0, LevelCurve.comp(comp.withOn(false), 0), CLOSE);
	}

	@Test
	void theLimiterIsAFlatTop() {
		Limiter limiter = new Limiter(true, -12, 150);
		assertEquals(-12, LevelCurve.limiter(limiter, 0), CLOSE);
		assertEquals(-20, LevelCurve.limiter(limiter, -20), CLOSE);
		assertEquals(0, LevelCurve.limiter(limiter.withOn(false), 0), CLOSE);
	}
}
