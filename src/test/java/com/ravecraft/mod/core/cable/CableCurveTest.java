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
}
