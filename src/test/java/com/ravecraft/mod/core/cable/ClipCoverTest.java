package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClipCoverTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);

	@Test
	void aClipSitsInTheCellOffItsFace() {
		DevicePos host = new DevicePos(3, 1, 4);
		assertEquals(new DevicePos(3, 2, 4), ClipCover.cell(new Clip(host, ClipFace.UP, new Vec(3.5, 2.06, 4.5))));
		assertEquals(new DevicePos(2, 1, 4), ClipCover.cell(new Clip(host, ClipFace.WEST, new Vec(2.94, 1.5, 4.5))));
	}

	@Test
	void theCellOfALaidOrLooseClipIsCovered() {
		CableGraph graph = new CableGraph();
		Device top = new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.NORTH, false);
		Clip up = new Clip(new DevicePos(2, 0, 1), ClipFace.UP, new Vec(2.5, 1.06, 1.5));
		Clip side = new Clip(new DevicePos(2, 0, 3), ClipFace.NORTH, new Vec(2.5, 0.5, 2.94));
		graph.connect(new CableEnd(new SocketRef(new DevicePos(0, 0, 0), 0), top),
				new CableEnd(new SocketRef(new DevicePos(4, 0, 0), 0), top), 0, List.of(up), LIMITS);
		graph.loose().leave(new CableEnd(new SocketRef(new DevicePos(0, 0, 0), 1), top), 0, List.of(side), LIMITS);
		assertTrue(ClipCover.covered(graph, new DevicePos(2, 1, 1)));
		assertTrue(ClipCover.covered(graph, new DevicePos(2, 0, 2)));
		assertFalse(ClipCover.covered(graph, new DevicePos(2, 0, 4)), "the other side of the block is free");
		assertFalse(ClipCover.covered(graph, new DevicePos(2, 1, 3)), "above the block, nothing");
	}
}
