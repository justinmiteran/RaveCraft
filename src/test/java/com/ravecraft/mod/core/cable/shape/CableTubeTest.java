package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class CableTubeTest {
	private static final float EPSILON = 1.0E-5F;
	private static final float HALF = CableTube.PIXEL / 2;
	private static final Vec ORIGIN = new Vec(0, 0, 0);

	@Test
	void localIsRelativeToOrigin() {
		Vector3f local = CableTube.local(new Vec(1.5, 2, 3), new Vec(1, 1, 1));
		assertEquals(new Vector3f(0.5F, 1, 2), local);
	}

	@Test
	void straightSectionIsOnePixelWide() {
		Vector3f[][] rings = CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(1, 0, 0)), ORIGIN);
		assertEquals(CableTube.SIDES, rings[0].length);
		for (Vector3f corner : rings[0]) {
			assertEquals(0, corner.x, EPSILON);
			assertEquals(HALF, Math.abs(corner.y), EPSILON);
			assertEquals(HALF, Math.abs(corner.z), EPSILON);
		}
	}

	@Test
	void alongCountsPixels() {
		Vector3f[][] rings = CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(1, 0, 0), new Vec(2, 0, 0)), ORIGIN);
		assertArrayEquals(new float[] {0, 16, 32}, CableTube.along(rings), EPSILON);
	}

	@Test
	void rightAngleIsMitred() {
		Vector3f[][] rings = CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(1, 0, 0), new Vec(1, 0, 1)), ORIGIN);
		Vector3f bend = new Vector3f(-1, 0, 1).normalize();
		float widest = widestAlong(rings[1], new Vector3f(1, 0, 0), bend);
		assertEquals(HALF * (float) Math.sqrt(2), widest, EPSILON);
	}

	@Test
	void sharpBendMitreIsCapped() {
		Vector3f[][] rings = CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(1, 0, 0), new Vec(0, 0, 0.05)),
				ORIGIN);
		float widest = widestAlong(rings[1], new Vector3f(1, 0, 0), new Vector3f(1, 0, 0));
		assertTrue(widest > 2 * HALF, "the bend is stretched");
		assertTrue(widest <= 3 * HALF + EPSILON, "the stretch is capped at three times");
	}

	@Test
	void verticalCableHasFiniteSection() {
		Vector3f[][] rings = CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(0, 1, 0), new Vec(0, 2, 0)), ORIGIN);
		assertFinite(rings);
		assertEquals(CableTube.PIXEL, rings[1][0].distance(rings[1][1]), EPSILON);
	}

	@Test
	void repeatedPointHasFiniteSection() {
		assertFinite(CableTube.rings(List.of(new Vec(0, 0, 0), new Vec(1, 0, 0), new Vec(1, 0, 0), new Vec(2, 0, 0)),
				ORIGIN));
	}

	@Test
	void betweenInterpolatesCorners() {
		Vector3f[] start = {new Vector3f(0), new Vector3f(0), new Vector3f(0), new Vector3f(0)};
		Vector3f[] end = {new Vector3f(2), new Vector3f(2), new Vector3f(2), new Vector3f(2)};
		for (Vector3f corner : CableTube.between(start, end, 0.5F)) {
			assertEquals(new Vector3f(1), corner);
		}
	}

	@Test
	void centreIsMiddleOfOppositeCorners() {
		Vector3f[] ring = {new Vector3f(1, 1, 0), new Vector3f(-1, 1, 0), new Vector3f(-1, -1, 0), new Vector3f(1, -1,
				0)};
		assertEquals(new Vector3f(0), CableTube.centre(ring));
	}

	private static float widestAlong(Vector3f[] ring, Vector3f centre, Vector3f way) {
		float widest = 0;
		for (Vector3f corner : ring) {
			widest = Math.max(widest, Math.abs(new Vector3f(corner).sub(centre).dot(way)));
		}
		return widest;
	}

	private static void assertFinite(Vector3f[][] rings) {
		for (Vector3f[] ring : rings) {
			for (Vector3f corner : ring) {
				assertTrue(corner.isFinite(), "corner " + corner + " is finite");
			}
		}
	}
}
