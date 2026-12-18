package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClipCoverTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);

	@Test
	void theCellOfALaidOrLooseClipIsCovered() {
		CableGraph graph = new CableGraph();
		Device top = Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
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
