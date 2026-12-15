package com.ravecraft.mod.core.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SignalFlowTest {
	private static final DevicePos PLAYER = at(0);
	private final CableStore store = new CableStore();

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private void player(int x) {
		store.putDevice(at(x), Device.player(Facing4.NORTH, true));
	}

	private void top(int x) {
		store.putDevice(at(x), Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH));
	}

	private void cable(int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	private Flow flow() {
		return SignalFlow.from(store, PLAYER);
	}

	@Test
	void aChainIsReadInOrder() {
		player(0);
		top(2);
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		assertEquals(List.of(new Fed(at(2), 0, 1), new Fed(at(4), 0, 2)), flow().fed());
		assertEquals(List.of(), flow().output(1));
	}

	@Test
	void aChainBuiltBackwardsReadsTheSame() {
		player(0);
		top(2);
		top(4);
		cable(4, 1, 2, 0);
		cable(2, 1, 0, 1);
		assertEquals(List.of(at(2), at(4)), flow().output(1));
	}

	@Test
	void bothOutputsAreReadLeftFirst() {
		player(0);
		top(2);
		top(-2);
		cable(0, 1, 2, 0);
		cable(0, 0, -2, 0);
		assertEquals(List.of(at(-2), at(2)), flow().speakers());
	}

	@Test
	void aLoopThroughThePlayerFeedsItsSpeakersTwice() {
		player(0);
		top(2);
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		cable(4, 1, 0, 1);
		assertEquals(List.of(), flow().fed());
		assertEquals(Set.of(at(2), at(4)), flow().fedTwice());
	}

	@Test
	void anUnknownDeviceStillPassesTheSignal() {
		player(0);
		top(4);
		cable(0, 0, 2, 0);
		cable(2, 1, 4, 0);
		assertEquals(List.of(at(2), at(4)), flow().output(0));
	}

	@Test
	void aSpeakerWithNoPlayerIsNotFed() {
		top(2);
		top(4);
		cable(2, 1, 4, 0);
		assertEquals(List.of(), SignalFlow.from(store, at(2)).fed());
	}
}
