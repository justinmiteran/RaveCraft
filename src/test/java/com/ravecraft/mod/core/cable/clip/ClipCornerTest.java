package com.ravecraft.mod.core.cable.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.geometry.Vec;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClipCornerTest {
	private static final double OFF = 1 / 16.0;
	private static final DevicePos HOST = new DevicePos(0, 10, 0);
	private static final Clip SOUTH = Clip.on(HOST, ClipFace.SOUTH, new Vec(0.25, 10.5, 1));

	@Test
	void isJustOffTheEdgeHalfwayBetweenClipsAsFarFromIt() {
		Clip under = Clip.on(HOST, ClipFace.DOWN, new Vec(0.75, 10, 0.5));
		Vec corner = new Vec(0.5, 10 - OFF, 1 + OFF);
		assertEquals(Optional.of(corner), ClipCorner.between(SOUTH, under));
		assertEquals(Optional.of(corner), ClipCorner.between(under, SOUTH));
	}

	@Test
	void isNoneOnOneFaceOrOnOppositeFaces() {
		assertTrue(ClipCorner.between(SOUTH, Clip.on(HOST, ClipFace.SOUTH, new Vec(0.75, 10.5, 1))).isEmpty());
		assertTrue(ClipCorner.between(SOUTH, Clip.on(HOST, ClipFace.NORTH, new Vec(0.75, 10.5, 0))).isEmpty());
	}

	@Test
	void isNoneInTheCornerOfAWallAndACeiling() {
		Clip ceiling = Clip.on(new DevicePos(0, 12, 1), ClipFace.DOWN, new Vec(0.5, 12, 1.5));
		assertTrue(ClipCorner.between(SOUTH, ceiling).isEmpty());
	}
}
