package com.ravecraft.mod.core.cable.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import org.junit.jupiter.api.Test;

class ClipPoseTest {
	private static final double EPS = 1e-9;

	private static double dot(Vec a, Vec b) {
		return a.x() * b.x() + a.y() * b.y() + a.z() * b.z();
	}

	private static Clip clip(ClipFace face) {
		return new Clip(new DevicePos(0, 0, 0), face, new Vec(0.5, 0.5, 0.5));
	}

	@Test
	void alongFollowsTheCableOnAWall() {
		ClipPose pose = ClipPose.of(clip(ClipFace.NORTH), new Vec(0, 0, 0), new Vec(3, 4, -2));
		assertEquals(0.6, pose.along().x(), EPS);
		assertEquals(0.8, pose.along().y(), EPS);
		assertEquals(0, pose.along().z(), EPS);
	}

	@Test
	void alongFallsBackWhenTheCableLeavesStraightOut() {
		Vec out = new Vec(0, 0, -5);
		Vec floor = ClipPose.of(clip(ClipFace.UP), new Vec(0, 0, 0), new Vec(0, 5, 0)).along();
		assertEquals(new Vec(1, 0, 0), floor);
		Vec wall = ClipPose.of(clip(ClipFace.NORTH), new Vec(0, 0, 0), out).along();
		assertEquals(new Vec(0, 1, 0), wall);
	}

	@Test
	void axesAreOrthonormal() {
		for (ClipFace face : ClipFace.values()) {
			ClipPose pose = ClipPose.of(clip(face), new Vec(1, 2, 3), new Vec(-4, 7, 0.5));
			assertEquals(1, dot(pose.along(), pose.along()), EPS);
			assertEquals(1, dot(pose.across(), pose.across()), EPS);
			assertEquals(0, dot(pose.along(), pose.normal()), EPS);
			assertEquals(0, dot(pose.across(), pose.normal()), EPS);
			assertEquals(0, dot(pose.along(), pose.across()), EPS);
		}
	}
}
