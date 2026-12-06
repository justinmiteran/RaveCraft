package com.ravecraft.mod.core.acoustics.debug.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import org.junit.jupiter.api.Test;

class DashesTest {
	private static final double PERIOD = 0.8;
	private static final double EPSILON = 1e-9;
	private static final Vec START = new Vec(0, 0, 0);

	@Test
	void emptySegmentHasNoDash() {
		assertTrue(Dashes.along(START, START, PERIOD, 16).isEmpty());
	}

	@Test
	void shortSegmentUsesBasePeriod() {
		List<Dashes.Dash> dashes = Dashes.along(START, new Vec(2, 0, 0), PERIOD, 16);
		assertEquals(3, dashes.size());
		assertEquals(0.8, dashes.get(1).from().x(), EPSILON);
		assertEquals(1.2, dashes.get(1).to().x(), EPSILON);
	}

	@Test
	void longSegmentIsCappedAtMaxDashes() {
		List<Dashes.Dash> dashes = Dashes.along(START, new Vec(100, 0, 0), PERIOD, 16);
		assertEquals(16, dashes.size());
		assertEquals(6.25, dashes.get(1).from().x(), EPSILON);
	}

	@Test
	void lastDashStopsAtEnd() {
		List<Dashes.Dash> dashes = Dashes.along(START, new Vec(1, 0, 0), PERIOD, 16);
		assertEquals(2, dashes.size());
		assertEquals(1.0, dashes.get(1).to().x(), EPSILON);
	}
}
