package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import org.junit.jupiter.api.Test;

class CableCurveTest {
	private static double length(List<Vec> points) {
		double sum = 0;
		for (int i = 1; i < points.size(); i++) {
			Vec a = points.get(i - 1);
			Vec b = points.get(i);
			sum += Math.sqrt(Math.pow(b.x() - a.x(), 2) + Math.pow(b.y() - a.y(), 2) + Math.pow(b.z() - a.z(), 2));
		}
		return sum;
	}

	@Test
	void endsAreExactAndPiecesLimited() {
		Vec a = new Vec(1, 2, 3);
		Vec b = new Vec(40, 9, -20);
		List<Vec> points = CableCurve.points(a, b);
		assertEquals(a, points.getFirst());
		assertEquals(b, points.getLast());
		assertTrue(points.size() <= 25);
	}

	@Test
	void hangsWithEightPercentOfSlack() {
		assertEquals(4 * 1.08, length(CableCurve.points(new Vec(0, 5, 0), new Vec(4, 5, 0))), 0.03);
	}

	@Test
	void isSymmetricBetweenLevelEnds() {
		List<Vec> points = CableCurve.points(new Vec(0, 0, 0), new Vec(4, 0, 0));
		for (int i = 0; i < points.size(); i++) {
			assertEquals(points.get(i).y(), points.get(points.size() - 1 - i).y(), 1e-9);
		}
	}

	@Test
	void neverDropsMoreThanABlockAndAHalfUnderBothEnds() {
		CableCurve.points(new Vec(0, 10, 0), new Vec(60, 11, 0)).forEach(p -> assertTrue(p.y() >= 8.5 - 1e-9));
	}

	@Test
	void verticalAndEmptyCablesAreFinite() {
		for (Vec end : List.of(new Vec(0, 6, 0), new Vec(0, 0, 0), new Vec(0.001, 3, 0))) {
			CableCurve.points(new Vec(0, 0, 0), end).forEach(p -> assertTrue(Double.isFinite(p.x() + p.y() + p.z())));
		}
	}

	/** A floor whose top is at y = 10, solid below it. */
	private static final CableCurve.Ground FLOOR = (x, y, z) -> y < 10 ? 10 : Double.NaN;

	@Test
	void restsOnTheGroundInsteadOfCrossingIt() {
		List<Vec> points = CableCurve.points(new Vec(0, 10.5, 0), new Vec(6, 10.5, 0), FLOOR);
		points.forEach(p -> assertTrue(p.y() >= 10 + CableCurve.REST - 1e-9, "under the floor: " + p));
		assertTrue(points.stream().anyMatch(p -> p.y() < 10.1), "the cable should lie on the floor");
	}

	@Test
	void keepsItsEndsWhereverTheGroundIs() {
		Vec a = new Vec(0, 9, 0);
		Vec b = new Vec(5, 9.5, 0);
		List<Vec> points = CableCurve.points(a, b, FLOOR);
		assertEquals(a, points.getFirst());
		assertEquals(b, points.getLast());
	}

	/** The floor, with a block from x = 2 to x = 3 standing on it. */
	private static final CableCurve.Ground BLOCK_ON_FLOOR = (x, y, z) -> {
		if (x >= 2 && x < 3 && y < 11) {
			return 11;
		}
		return y < 10 ? 10 : Double.NaN;
	};

	@Test
	void climbsOverABlockWithoutCuttingThroughIt() {
		List<Vec> points = CableCurve.points(new Vec(0, 10.5, 0), new Vec(5, 10.5, 0), BLOCK_ON_FLOOR);
		double tolerance = 1.0 / 16;
		for (int i = 0; i + 1 < points.size(); i++) {
			Vec a = points.get(i);
			Vec b = points.get(i + 1);
			for (int k = 1; k < 8; k++) {
				double t = k / 8.0;
				Vec p = new Vec(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
				double depth = Math.min(Math.min(p.x() - 2, 3 - p.x()), Math.min(11 - p.y(), p.y() - 10));
				assertTrue(depth < tolerance, "through the block at " + p);
			}
		}
	}

	@Test
	void hangsFreelyAboveTheGround() {
		assertEquals(CableCurve.points(new Vec(0, 15, 0), new Vec(4, 15, 0)),
				CableCurve.points(new Vec(0, 15, 0), new Vec(4, 15, 0), FLOOR));
	}
}
