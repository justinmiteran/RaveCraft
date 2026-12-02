package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class LayClipsTest {
	private static final DevicePos HOST = new DevicePos(1, 0, 0);
	private static final Clip A = new Clip(HOST, ClipFace.UP, new Vec(1.25, 1.06, 0.5));
	private static final Clip B = new Clip(HOST, ClipFace.UP, new Vec(1.75, 1.06, 0.5));

	@Test
	void theNearestClipOfTheFaceWithinReachIsAimed() {
		List<Clip> clips = List.of(A, B);
		assertEquals(OptionalInt.of(1), LayClips.aimed(clips, HOST, ClipFace.UP, new Vec(1.7, 1, 0.5)));
		assertEquals(OptionalInt.of(0), LayClips.aimed(clips, HOST, ClipFace.UP, new Vec(1.3, 1, 0.5)));
		assertEquals(OptionalInt.empty(), LayClips.aimed(clips, HOST, ClipFace.UP, new Vec(1.5, 1, 0.5)));
		assertEquals(OptionalInt.empty(), LayClips.aimed(clips, HOST, ClipFace.DOWN, new Vec(1.7, 1, 0.5)));
		assertEquals(OptionalInt.empty(), LayClips.aimed(clips, new DevicePos(2, 0, 0), ClipFace.UP,
				new Vec(1.7, 1, 0.5)));
	}

	@Test
	void takingClipsBackRefundsTheirPaidItems() {
		assertEquals(2, LayClips.takeBackRefund(2, 3, false), "two of three paid clips");
		assertEquals(3, LayClips.takeBackRefund(3, 3, false), "all paid clips");
		assertEquals(2, LayClips.takeBackRefund(3, 3, true), "the owned piece is not refunded");
		assertEquals(0, LayClips.takeBackRefund(2, 0, false), "creative clips cost nothing");
		assertEquals(0, LayClips.takeBackRefund(2, 0, true), "never negative");
	}
}
