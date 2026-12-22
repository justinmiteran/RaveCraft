package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LayEditsTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	private final CableGraph graph = new CableGraph();

	private static Device speaker() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	private static SocketRef socket(int x) {
		return new SocketRef(new DevicePos(x, 0, 0), 0);
	}

	private static List<Clip> clips(int count) {
		return IntStream.range(0, count)
				.mapToObj(i -> new Clip(new DevicePos(i, 0, 1), ClipFace.UP, new Vec(i + 0.5, 0.5, 1.5))).toList();
	}

	@Test
	void aLooseCableIsLaidOnFromItsSocket() {
		graph.loose().leave(new CableEnd(socket(0), speaker()), Segment.NO_COLOR, clips(2), LIMITS);
		assertEquals(Optional.of(socket(0)), LayEdits.start(graph, new ClipHit(socket(0), 1, true)));
		assertEquals(Optional.of(socket(0)), LayEdits.start(graph, new ClipHit(socket(0), 0, true)));
	}

	@Test
	void aCutIsLaidOnFromTheSideOfTheHand() {
		graph.connect(new CableEnd(socket(0), speaker()), new CableEnd(socket(3), speaker()), Segment.NO_COLOR, clips(3),
				LIMITS);
		assertEquals(Optional.of(socket(0)), LayEdits.start(graph, new ClipHit(socket(0), 0, false)));
		assertEquals(Optional.of(socket(0)), LayEdits.start(graph, new ClipHit(socket(0), 1, false)));
		assertEquals(Optional.of(socket(3)), LayEdits.start(graph, new ClipHit(socket(0), 2, false)));
		assertEquals(graph.clips().pick(new ClipHit(socket(0), 2, false)).hand().start(), socket(3));
	}

	@Test
	void aClipThatIsGoneHasNoStart() {
		assertEquals(Optional.empty(), LayEdits.start(graph, new ClipHit(socket(0), 0, true)));
		assertEquals(Optional.empty(), LayEdits.start(graph, new ClipHit(socket(0), 0, false)));
	}

	@Test
	void takingClipsBackRefundsTheirPaidItems() {
		assertEquals(2, LayEdits.takeBackRefund(2, 3, false), "two of three paid clips");
		assertEquals(3, LayEdits.takeBackRefund(3, 3, false), "all paid clips");
		assertEquals(2, LayEdits.takeBackRefund(3, 3, true), "the owned piece is not refunded");
		assertEquals(0, LayEdits.takeBackRefund(2, 0, false), "creative clips cost nothing");
		assertEquals(0, LayEdits.takeBackRefund(2, 0, true), "never negative");
	}
}
