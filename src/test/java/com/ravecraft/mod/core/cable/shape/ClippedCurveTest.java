package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClippedCurveTest {
	private static final DevicePos HOST = new DevicePos(0, 10, 0);

	/** A wall from x = 0 to 1, z = 0 to 1, rising from y = 10 to y = 26: each block's top is where it stops. */
	private static final CableCurve.Ground WALL = (x, y, z) -> {
		boolean inside = x >= 0 && x < 1 && z >= 0 && z < 1;
		return inside && y >= 10 && y < 26 ? Math.floor(y) + 1 : Double.NaN;
	};

	/** A single block from (0, 10, 0) to (1, 11, 1). */
	private static final CableCurve.Ground BLOCK = (x, y, z) -> {
		boolean inside = x >= 0 && x < 1 && z >= 0 && z < 1;
		return inside && y >= 10 && y < 11 ? 11 : Double.NaN;
	};

	@Test
	void turnsAroundTheCornerOfItsHostWithoutClimbingIt() {
		Clip east = Clip.on(HOST, ClipFace.EAST, new Vec(1, 10.5, 0.5));
		Clip north = Clip.on(HOST, ClipFace.NORTH, new Vec(0.5, 10.5, 0));
		List<Vec> points = ClippedCurve.points(new Vec(3, 10.5, 0.5), List.of(east, north), new Vec(0.5, 10.5, -2),
				WALL);
		double highest = Math.max(east.spot().y(), north.spot().y());
		points.forEach(p -> assertTrue(p.y() <= highest + 1e-9, "climbs the corner to " + p));
	}

	@Test
	void goesAroundTheEdgeFromTheSideToTheUnderside() {
		Clip side = Clip.on(HOST, ClipFace.SOUTH, new Vec(0.25, 10.5, 1));
		Clip under = Clip.on(HOST, ClipFace.DOWN, new Vec(0.75, 10, 0.5));
		staysOutside(ClippedCurve.points(side.spot(), List.of(side, under), under.spot(), BLOCK));
		staysOutside(ClippedCurve.points(under.spot(), List.of(under, side), side.spot(), BLOCK));
	}

	@Test
	void goesAroundTheEdgeFromTheSideToTheTopAndBetweenTwoSides() {
		Clip side = Clip.on(HOST, ClipFace.SOUTH, new Vec(0.25, 10.5, 1));
		Clip top = Clip.on(HOST, ClipFace.UP, new Vec(0.75, 11, 0.5));
		Clip east = Clip.on(HOST, ClipFace.EAST, new Vec(1, 10.25, 0.5));
		staysOutside(ClippedCurve.points(side.spot(), List.of(side, top), top.spot(), BLOCK));
		staysOutside(ClippedCurve.points(side.spot(), List.of(side, east), east.spot(), BLOCK));
	}

	/** A wall along x at z = -1 under a slab three blocks deep, as built on the test map. */
	private static final CableCurve.Ground SHELTER = (x, y, z) -> {
		boolean wall = z >= -1 && z < 0 && y >= 0 && y < 4;
		boolean slab = z >= -1 && z < 2 && y >= 3 && y < 4;
		return x >= -4 && x < 4 && (wall || slab) ? Math.floor(y) + 1 : Double.NaN;
	};

	@Test
	void goesAroundTheSlabFromItsUndersideToItsTop() {
		Clip under = Clip.on(new DevicePos(0, 3, 1), ClipFace.DOWN, new Vec(0.4375, 3, 1.25));
		Clip top = Clip.on(new DevicePos(0, 3, 0), ClipFace.UP, new Vec(0.875, 4, 0.375));
		staysOutside(ClippedCurve.points(under.spot(), List.of(under, top), top.spot(), SHELTER), SHELTER);
		staysOutside(ClippedCurve.points(top.spot(), List.of(top, under), under.spot(), SHELTER), SHELTER);
	}

	@Test
	void goesAroundTheSlabFromTheWallUnderItToItsTop() {
		Clip wall = Clip.on(new DevicePos(0, 1, -1), ClipFace.SOUTH, new Vec(0.5, 1.5, 0));
		Clip top = Clip.on(new DevicePos(1, 3, -1), ClipFace.UP, new Vec(1.5, 4, -0.5));
		staysOutside(ClippedCurve.points(wall.spot(), List.of(wall, top), top.spot(), SHELTER), SHELTER);
	}

	@Test
	void goesAroundBetweenTheTwoSidesOfAWall() {
		Clip south = Clip.on(new DevicePos(3, 1, -1), ClipFace.SOUTH, new Vec(3.25, 1.5, 0));
		Clip north = Clip.on(new DevicePos(3, 1, -1), ClipFace.NORTH, new Vec(3.75, 1.25, -1));
		staysOutside(ClippedCurve.points(south.spot(), List.of(south, north), north.spot(), SHELTER), SHELTER);
		staysOutside(ClippedCurve.points(south.spot(), List.of(south, north), north.spot(), WALL_ON_GROUND), WALL_ON_GROUND);
	}

	/** A low wall without ends on solid ground: the only way is over it. */
	private static final CableCurve.Ground WALL_ON_GROUND = (x, y, z) -> y < 0 || z >= -1 && z < 0 && y < 2
			? Math.floor(y) + 1 : Double.NaN;

	@Test
	void stillLiesOverALowWallBetweenTwoClipsOnTheGround() {
		Clip south = Clip.on(new DevicePos(0, -1, 1), ClipFace.UP, new Vec(0.5, 0, 1.5));
		Clip north = Clip.on(new DevicePos(0, -1, -3), ClipFace.UP, new Vec(0.5, 0, -2.5));
		List<Vec> points = ClippedCurve.points(south.spot(), List.of(south, north), north.spot(), LOW_WALL);
		points.forEach(p -> assertEquals(0.5, p.x(), 1e-9, "goes around by " + p));
		assertTrue(ClippedCurve.passes(south, north, LOW_WALL));
	}

	/** Solid ground with a wall two blocks high and three blocks long. */
	private static final CableCurve.Ground LOW_WALL = (x, y, z) -> y < 0 || z >= -1 && z < 0 && y < 2 && x >= -1 && x < 2
			? Math.floor(y) + 1 : Double.NaN;

	@Test
	void findsNoWayIntoAClosedRoom() {
		CableCurve.Ground room = (x, y, z) -> {
			boolean hollow = Math.floor(x) == 0 && Math.floor(y) == 1 && Math.floor(z) == 0;
			return hollow || y < 0 || y >= 3 ? Double.NaN : Math.floor(y) + 1;
		};
		Clip inside = Clip.on(new DevicePos(0, 0, 0), ClipFace.UP, new Vec(0.5, 1, 0.5));
		Clip above = Clip.on(new DevicePos(0, 2, 0), ClipFace.UP, new Vec(0.5, 3, 0.5));
		assertTrue(!ClippedCurve.passes(above, inside, room));
		assertTrue(ClippedCurve.passes(above, Clip.on(new DevicePos(2, 2, 0), ClipFace.UP, new Vec(2.5, 3, 0.5)), room));
	}

	@Test
	void goesStraightBetweenTwoFacesWithNothingInTheWay() {
		Clip side = Clip.on(HOST, ClipFace.SOUTH, new Vec(0.5, 10.5, 1));
		Clip under = Clip.on(new DevicePos(0, 12, 3), ClipFace.DOWN, new Vec(0.5, 12, 3.5));
		List<Vec> points = ClippedCurve.points(side.spot(), List.of(side, under), under.spot(), BLOCK);
		assertEquals(CableCurve.points(side.spot(), under.spot()), points);
	}

	private static void staysOutside(List<Vec> points) {
		staysOutside(points, BLOCK);
	}

	/** Checks each piece of a cable, finely, against the inside of {@code ground}. */
	private static void staysOutside(List<Vec> points, CableCurve.Ground ground) {
		for (int i = 1; i < points.size(); i++) {
			Vec a = points.get(i - 1);
			Vec b = points.get(i);
			for (int k = 0; k <= 20; k++) {
				double part = k / 20.0;
				Vec p = new Vec(a.x() + (b.x() - a.x()) * part, a.y() + (b.y() - a.y()) * part,
						a.z() + (b.z() - a.z()) * part);
				assertTrue(Double.isNaN(ground.top(p.x(), p.y(), p.z())), "runs inside the block at " + p);
			}
		}
	}

	@Test
	void stillLiesOnTheTopItIsClippedTo() {
		Clip west = Clip.on(HOST, ClipFace.UP, new Vec(0.1, 11, 0.5));
		Clip east = Clip.on(HOST, ClipFace.UP, new Vec(0.9, 11, 0.5));
		List<Vec> points = ClippedCurve.points(new Vec(-1, 11.5, 0.5), List.of(west, east), new Vec(2, 11.5, 0.5),
				BLOCK);
		points.stream().filter(p -> p.x() > 0.1 && p.x() < 0.9)
				.forEach(p -> assertTrue(p.y() >= 11 + CableCurve.REST - 1e-9, "sinks into the top at " + p));
	}

	@Test
	void endingOnItsLastClipRepeatsNoPoint() {
		Clip east = Clip.on(HOST, ClipFace.EAST, new Vec(1, 10.5, 0.5));
		List<Vec> points = ClippedCurve.points(new Vec(4, 11, 0.5), List.of(east), east.spot(), WALL);
		for (int i = 1; i < points.size(); i++) {
			assertTrue(!points.get(i).equals(points.get(i - 1)), "repeats " + points.get(i));
		}
	}
}
