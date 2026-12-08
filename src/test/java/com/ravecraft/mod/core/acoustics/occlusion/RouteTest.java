package com.ravecraft.mod.core.acoustics.occlusion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

class RouteTest {
	private static final double MAX = 60;
	private static final double EPS = 1e-9;

	@Test
	void aLonePathKeepsItsLosses() {
		Occlusion o = Route.sum(List.of(new Route(12, 4, null, null)), MAX);
		assertEquals(12, o.lossDb(), EPS);
		assertEquals(4, o.highLossDb(), EPS);
	}

	@Test
	void twoEqualPathsLoseThreeDecibelsLess() {
		Route path = new Route(20, 0, null, null);
		assertEquals(20 - 10 * Math.log10(2), Route.sum(List.of(path, path), MAX).lossDb(), EPS);
	}

	@Test
	void lossesAreCapped() {
		Occlusion o = Route.sum(List.of(new Route(90, 90, null, null)), MAX);
		assertEquals(MAX, o.lossDb(), EPS);
		assertEquals(MAX, o.highLossDb(), EPS);
	}

	@Test
	void nothingGettingThroughIsMute() {
		assertSame(Occlusion.MUTE, Route.sum(List.of(Route.SKIPPED), MAX));
	}

	@Test
	void aLosslessPathLosesPositiveZero() {
		assertEquals(0.0, Route.sum(List.of(new Route(0, 0, null, null)), MAX).lossDb());
	}
}
