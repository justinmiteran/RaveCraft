package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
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
