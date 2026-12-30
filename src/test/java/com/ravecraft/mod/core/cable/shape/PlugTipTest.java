package com.ravecraft.mod.core.cable.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.geometry.Vec;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlugTipTest {
	private static final Vec NORTH = ClipFace.NORTH.normal();
	private static final CableCurve.Ground OPEN = (x, y, z) -> Double.NaN;

	/** A wall four blocks high north of z = 0. */
	private static final CableCurve.Ground WALL = (x, y, z) -> z < 0 && z >= -1 && y >= 0 && y < 4 ? Math.floor(y) + 1
			: Double.NaN;

	@Test
	void isTheEndOfThePlugInTheOpen() {
		assertEquals(new Vec(0.5, 0.2, 1 - Pixels.of(2)), PlugTip.of(new Vec(0.5, 0.2, 1), NORTH, OPEN));
	}

	@Test
	void staysInFrontOfTheWallBehindTheDevice() {
		Vec tip = PlugTip.of(new Vec(0.5, 0.2, Pixels.ONE), NORTH, WALL);
		assertEquals(new Vec(0.5, 0.2, Pixels.of(0.5)), tip);
	}

	@Test
	void staysInTheDeviceWithoutAnyRoom() {
		assertEquals(new Vec(0.5, 0.2, Pixels.of(0.5)), PlugTip.of(new Vec(0.5, 0.2, 0), NORTH, WALL));
	}

	@Test
	void aCableFromADeviceAgainstAWallDoesNotClimbTheWall() {
		Vec tip = PlugTip.of(new Vec(0.5, 0.2, Pixels.ONE), NORTH, WALL);
		Clip clip = Clip.on(new DevicePos(2, 1, -1), ClipFace.SOUTH, new Vec(2.5, 1.5, 0));
		ClippedCurve.points(tip, List.of(clip), clip.spot(), WALL)
				.forEach(p -> assertTrue(p.y() <= clip.spot().y() && p.z() >= 0, "goes into the wall at " + p));
	}
}
