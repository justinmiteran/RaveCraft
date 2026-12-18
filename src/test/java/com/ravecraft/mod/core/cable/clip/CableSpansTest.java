package com.ravecraft.mod.core.cable.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import org.junit.jupiter.api.Test;

class CableSpansTest {
	private static Clip clip(double x) {
		return new Clip(new DevicePos(0, 0, 0), ClipFace.UP, new Vec(x, 0, 0));
	}

	@Test
	void pointsGoFromSocketThroughClipsToSocket() {
		Clip c1 = clip(1);
		Clip c2 = clip(2);
		Vec from = new Vec(0, 0, 0);
		Vec to = new Vec(3, 0, 0);
		assertEquals(List.of(from, c1.spot(), c2.spot(), to), CableSpans.points(from, List.of(c1, c2), to));
	}

	@Test
	void longestSpanIsMeasured() {
		List<Vec> points = List.of(new Vec(0, 0, 0), new Vec(3, 0, 0), new Vec(3, 4, 0));
		assertEquals(4.0, CableSpans.longest(points));
	}
}
