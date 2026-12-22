package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.Pixels;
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

	/** The floor, with a block from x = {@code from} to x = {@code from + 1}, z = 0 to z = 1, standing on it. */
	private static CableCurve.Ground blockOnFloor(double from) {
		return (x, y, z) -> {
			boolean inside = x >= from && x < from + 1 && y < 11;
			if (inside && z >= 0 && z < 1) {
				return 11;
			}
			return y < 10 ? 10 : Double.NaN;
		};
	}

	/** Every piece of {@code points} stays out of the block at {@code from}, but for a pixel. */
	private static void staysOutOfTheBlock(List<Vec> points, double from) {
		staysOutOfTheBlock(points, from, 11);
	}

	/** Every piece of {@code points} stays out of the blocks at {@code from}, up to {@code top}, but for a pixel. */
	private static void staysOutOfTheBlock(List<Vec> points, double from, double top) {
		double tolerance = Pixels.of(0.25);
		for (int i = 0; i + 1 < points.size(); i++) {
			Vec a = points.get(i);
			Vec b = points.get(i + 1);
			for (int k = 1; k < 16; k++) {
				double t = k / 16.0;
				Vec p = new Vec(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
				double depth = Math.min(Math.min(Math.min(p.x() - from, from + 1 - p.x()), Math.min(p.z(), 1 - p.z())),
						Math.min(top - p.y(), p.y() - 10));
				assertTrue(depth < tolerance, "through the block at " + p);
			}
		}
	}

	@Test
	void climbsOverABlockWithoutCuttingThroughIt() {
		staysOutOfTheBlock(CableCurve.points(new Vec(0, 10.5, 0.5), new Vec(5, 10.5, 0.5), blockOnFloor(2)), 2);
	}

	@Test
	void leavesABlockItLiesOnWithoutCuttingThroughIt() {
		staysOutOfTheBlock(CableCurve.points(new Vec(0.9, 10.5, 0.5), new Vec(12, 10.5, 0.5), blockOnFloor(1)), 1);
	}

	@Test
	void crossesABlockCornerWithoutCuttingThroughIt() {
		for (int turn = 0; turn < 12; turn++) {
			double angle = turn * Math.PI / 24;
			Vec far = new Vec(0.9 + 3 * Math.cos(angle), 10.5, 0.2 + 3 * Math.sin(angle));
			staysOutOfTheBlock(CableCurve.points(new Vec(0.9, 10.7, 0.2), far, blockOnFloor(1)), 1);
		}
	}

	@Test
	void climbsOverABlockEdgeFromItsSideWithoutCuttingThroughIt() {
		for (int turn = 0; turn < 12; turn++) {
			double angle = turn * Math.PI / 12;
			Vec far = new Vec(1.5 + 1.5 * Math.cos(angle), 10.4, 0.5 + 1.5 * Math.sin(angle));
			staysOutOfTheBlock(CableCurve.points(new Vec(1.5, 10.3, -0.15), far, blockOnFloor(1)), 1);
		}
	}

	/** The floor, with two blocks stacked from x = 1 to 2, z = 0 to 1: each block's top is where it stops. */
	private static final CableCurve.Ground COLUMN = (x, y, z) -> {
		boolean inside = x >= 1 && x < 2 && y < 12;
		if (inside && z >= 0 && z < 1 && y >= 10) {
			return Math.floor(y) + 1;
		}
		return y < 10 ? 10 : Double.NaN;
	};

	@Test
	void comesDownTheSideOfAColumnWithoutCuttingThroughIt() {
		for (int turn = 0; turn < 12; turn++) {
			double angle = turn * Math.PI / 12;
			Vec far = new Vec(1.5 + 1.6 * Math.cos(angle), 10.3, 0.5 + 1.6 * Math.sin(angle));
			staysOutOfTheBlock(CableCurve.points(new Vec(1.5, 12.2, 0.5), far, COLUMN), 1, 12);
		}
	}

	@Test
	void hangsFreelyAboveTheGround() {
		assertEquals(CableCurve.points(new Vec(0, 15, 0), new Vec(4, 15, 0)),
				CableCurve.points(new Vec(0, 15, 0), new Vec(4, 15, 0), FLOOR));
	}
}
