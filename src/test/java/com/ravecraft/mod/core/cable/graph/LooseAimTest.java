package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LooseAimTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	/** A floor whose top is at y = 1, everywhere. */
	private static final CableCurve.Ground FLOOR = (x, y, z) -> y < 1 ? 1 : Double.NaN;
	private static final CableCurve.Ground AIR = (x, y, z) -> Double.NaN;

	@Test
	void aPointNearTheLastClipAimsIt() {
		Vec end = new Vec(5.5, 1 + Pixels.ONE, 0.5);
		assertTrue(LooseAim.aims(new Vec(4.5, 1 + Pixels.ONE, 0.5), end, FLOOR, new Vec(5.5, 1, 0.9)));
		assertFalse(LooseAim.aims(new Vec(4.5, 1 + Pixels.ONE, 0.5), end, FLOOR, new Vec(5.5, 1, 1.1)));
	}

	@Test
	void aPointNearTheTrailingTailAimsIt() {
		Vec end = new Vec(5.5, 1 + Pixels.ONE, 0.5);
		Vec previous = new Vec(4.5, 1 + Pixels.ONE, 0.5);
		Vec pastTheTail = new Vec(6.3, 1, 0.5);
		assertTrue(end.distance(pastTheTail) > LooseTail.LENGTH);
		assertTrue(LooseAim.aims(previous, end, FLOOR, pastTheTail), "the tail trails east, away from the cable");
		assertFalse(LooseAim.aims(previous, end, FLOOR, new Vec(4.7, 1, 0.5 + 0.55)));
	}

	@Test
	void aPointNearTheHangingTailAimsIt() {
		Vec end = new Vec(0.5, 5, 0.5);
		assertTrue(LooseAim.aims(new Vec(0.5, 6, 3), end, AIR, new Vec(0.5, 4.2, 0.6)));
		assertFalse(LooseAim.aims(new Vec(0.5, 6, 3), end, AIR, new Vec(0.5, 3.8, 0.5)));
	}

	@Test
	void theClipBeforeTheLastOneOrTheSocketComesBeforeTheEnd() {
		Vec socket = new Vec(0, 0, 0);
		Clip a = new Clip(new DevicePos(1, 0, 0), ClipFace.UP, new Vec(1.5, 1, 0.5));
		Clip b = new Clip(new DevicePos(2, 0, 0), ClipFace.UP, new Vec(2.5, 1, 0.5));
		assertEquals(socket, LooseAim.previous(socket, List.of(a)));
		assertEquals(a.spot(), LooseAim.previous(socket, List.of(a, b)));
	}

	@Test
	void theNearestLooseEndOfTheGraphIsFound() {
		CableGraph graph = new CableGraph();
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
		Clip near = new Clip(new DevicePos(2, 0, 1), ClipFace.UP, new Vec(2.5, 1 + Pixels.ONE, 1.5));
		Clip far = new Clip(new DevicePos(2, 0, 4), ClipFace.UP, new Vec(2.5, 1 + Pixels.ONE, 4.5));
		graph.loose().leave(new CableEnd(new SocketRef(new DevicePos(0, 0, 0), 0), top), 0, List.of(near), LIMITS);
		graph.loose().leave(new CableEnd(new SocketRef(new DevicePos(0, 0, 0), 1), top), 0, List.of(far), LIMITS);
		assertEquals(Optional.of(List.of(near)),
				LooseAim.nearest(graph, FLOOR, new Vec(2.5, 1, 1.8), cable -> true).map(LooseCable::clips));
		assertTrue(LooseAim.nearest(graph, FLOOR, new Vec(2.5, 1, 3), cable -> true).isEmpty());
	}

	/** A loose cable at the socket (0,0,0) 0, through one clip on top of the block (2, 0, 1). */
	private static CableGraph oneLooseEnd() {
		CableGraph graph = new CableGraph();
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
		Clip clip = new Clip(new DevicePos(2, 0, 1), ClipFace.UP, new Vec(2.5, 1 + Pixels.ONE, 1.5));
		graph.loose().leave(new CableEnd(new SocketRef(new DevicePos(0, 0, 0), 0), top), 0, List.of(clip), LIMITS);
		return graph;
	}

	@Test
	void aLooseEndFarFromTheClickBuildsNoTail() {
		int[] asked = {0};
		CableCurve.Ground counted = (x, y, z) -> {
			asked[0]++;
			return FLOOR.top(x, y, z);
		};
		assertTrue(LooseAim.nearest(oneLooseEnd(), counted, new Vec(2.5, 1, 3), cable -> true).isEmpty());
		assertEquals(0, asked[0], "the ground of a far end is never asked");
	}

	@Test
	void anUnloadedLooseEndIsNeitherAimedNorLookedAt() {
		int[] asked = {0};
		CableCurve.Ground counted = (x, y, z) -> {
			asked[0]++;
			return FLOOR.top(x, y, z);
		};
		Vec near = new Vec(2.5, 1, 1.8);
		assertTrue(LooseAim.nearest(oneLooseEnd(), counted, near, cable -> true).isPresent());
		asked[0] = 0;
		assertTrue(LooseAim.nearest(oneLooseEnd(), counted, near, cable -> false).isEmpty());
		assertEquals(0, asked[0], "the ground of an unloaded end is never asked");
	}
}
