package com.ravecraft.mod.core.cable.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ClipTest {
	private static final DevicePos HOST = new DevicePos(1, 0, 0);
	private static final Clip A = new Clip(HOST, ClipFace.UP, new Vec(1.25, 1.06, 0.5));
	private static final Clip B = new Clip(HOST, ClipFace.UP, new Vec(1.75, 1.06, 0.5));

	@Test
	void theNearestClipOfTheFaceWithinReachIsAimed() {
		List<Clip> clips = List.of(A, B);
		assertEquals(OptionalInt.of(1), Clip.aimed(clips, HOST, ClipFace.UP, new Vec(1.7, 1, 0.5)));
		assertEquals(OptionalInt.of(0), Clip.aimed(clips, HOST, ClipFace.UP, new Vec(1.3, 1, 0.5)));
		assertEquals(OptionalInt.empty(), Clip.aimed(clips, HOST, ClipFace.UP, new Vec(1.5, 1, 0.5)));
		assertEquals(OptionalInt.empty(), Clip.aimed(clips, HOST, ClipFace.DOWN, new Vec(1.7, 1, 0.5)));
		assertEquals(OptionalInt.empty(), Clip.aimed(clips, new DevicePos(2, 0, 0), ClipFace.UP,
				new Vec(1.7, 1, 0.5)));
	}

	@Test
	void sitsOnlyOnItsOwnFaceOfItsOwnBlock() {
		assertTrue(A.sitsOn(HOST, ClipFace.UP));
		assertFalse(A.sitsOn(HOST, ClipFace.DOWN));
		assertFalse(A.sitsOn(new DevicePos(2, 0, 0), ClipFace.UP));
	}

	@Test
	void sitsInTheCellOffItsFace() {
		DevicePos host = new DevicePos(3, 1, 4);
		assertEquals(new DevicePos(3, 2, 4), new Clip(host, ClipFace.UP, new Vec(3.5, 2.06, 4.5)).cell());
		assertEquals(new DevicePos(2, 1, 4), new Clip(host, ClipFace.WEST, new Vec(2.94, 1.5, 4.5)).cell());
	}
}
