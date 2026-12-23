package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ravecraft.mod.core.geometry.Vec;

class ColumnCurveTest {
	private static final double EPSILON = 0.001;

	@Test
	void aims() {
		List<Integer> expected = List.of(0, 0, 1, 2, 4, 6, 9, 12, 16);
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			assertEquals(expected.get(place), ColumnCurve.aimDeg(place), "place " + place);
		}
	}

	@Test
	void poses() {
		assertPose(0, true, 4, 0);
		assertPose(0, false, -4, 0);
		assertPose(1, true, 4, 0);
		assertPose(1, false, -4, 0);
		assertPose(4, true, 4.440, 1.102);
		assertPose(4, false, -3.540, 1.660);
		assertPose(8, true, 6.494, 10.326);
		assertPose(8, false, -1.196, 12.531);
	}

	@Test
	void boxes() {
		assertBox(ColumnCurve.box(1, true), 8, 16, 1.5, 14);
		assertBox(ColumnCurve.box(8, false), 2.735, 10.735, 14.041, 26.541);
	}

	@Test
	void boxesStayWithinOneBlock() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			for (boolean upper : new boolean[] {true, false}) {
				ColumnCurve.Box box = ColumnCurve.box(place, upper);
				assertTrue(box.minY() >= -16 && box.maxY() <= 32, "y of place " + place);
				assertTrue(box.minZ() >= -16 && box.maxZ() <= 32, "z of place " + place);
			}
		}
	}

	/** The server drops a click more than a block from the centre of the block, on any axis. */
	@Test
	void outlinesStayWhereClicksCount() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			for (boolean upper : new boolean[] {true, false}) {
				ColumnCurve.Box cut = ColumnCurve.outline(place, upper);
				assertTrue(cut.minY() >= -8 && cut.maxY() <= 24, "y of place " + place);
				assertTrue(cut.minZ() >= -8 && cut.maxZ() <= 24, "z of place " + place);
				if (place < ColumnRules.MAX_BLOCKS) {
					assertEquals(ColumnCurve.box(place, upper), cut, "place " + place + " is not cut");
				}
			}
		}
		assertBox(ColumnCurve.outline(8, false), 2.735, 10.735, 14.041, 24);
	}

	@Test
	void sockets() {
		assertVec(new Vec(5.5, 4, 14), ColumnCurve.socket(1, 0));
		assertVec(new Vec(10.5, 4, 14), ColumnCurve.socket(1, 1));
		assertVec(new Vec(5.5, 8.458, 26.299), ColumnCurve.socket(8, 0));
	}

	@Test
	void socketHeightStaysInTheCell() {
		for (int place = 0; place <= ColumnRules.MAX_BLOCKS; place++) {
			double y = ColumnCurve.socket(place, 0).y();
			assertTrue(y > 0 && y < 16, "place " + place);
		}
	}

	private static void assertPose(int place, boolean upper, double up, double back) {
		ColumnCurve.Pose pose = ColumnCurve.pose(place, upper);
		assertEquals(up, pose.up(), EPSILON, "up of place " + place);
		assertEquals(back, pose.back(), EPSILON, "back of place " + place);
		assertEquals(ColumnCurve.aimDeg(place), pose.aimDeg());
	}

	private static void assertBox(ColumnCurve.Box box, double minY, double maxY, double minZ, double maxZ) {
		assertEquals(minY, box.minY(), EPSILON);
		assertEquals(maxY, box.maxY(), EPSILON);
		assertEquals(minZ, box.minZ(), EPSILON);
		assertEquals(maxZ, box.maxZ(), EPSILON);
	}

	private static void assertVec(Vec expected, Vec actual) {
		assertEquals(expected.x(), actual.x(), EPSILON);
		assertEquals(expected.y(), actual.y(), EPSILON);
		assertEquals(expected.z(), actual.z(), EPSILON);
	}
}
