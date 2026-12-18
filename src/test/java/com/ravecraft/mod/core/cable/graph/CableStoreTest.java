package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableStoreTest {
	private static final DevicePos HOST = new DevicePos(5, 0, 0);
	private final CableStore store = new CableStore();

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	private static Clip clip() {
		return new Clip(HOST, ClipFace.UP, new Vec(5.5, 1, 0.5));
	}

	private static Device speaker() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	@Test
	void aSegmentTakesBothSocketsAndCountsItsClips() {
		Segment segment = new Segment(new SocketRef(at(0), 0), new SocketRef(at(2), 1), Segment.NO_COLOR,
				List.of(clip()));
		store.plugSegment(segment);
		assertTrue(store.taken(new SocketRef(at(0), 0)));
		assertTrue(store.taken(new SocketRef(at(2), 1)));
		assertFalse(store.taken(new SocketRef(at(0), 1)));
		assertEquals(Set.of(HOST), store.clipHosts());
		store.unplugSegment(segment);
		assertNull(store.segment(new SocketRef(at(0), 0)));
		assertTrue(store.clipHosts().isEmpty());
	}

	@Test
	void aHostStaysWhileAnyCableHoldsAClipThere() {
		LooseCable first = new LooseCable(new SocketRef(at(0), 0), Segment.NO_COLOR, List.of(clip()));
		LooseCable second = new LooseCable(new SocketRef(at(1), 0), Segment.NO_COLOR, List.of(clip()));
		store.plugLoose(first);
		store.plugLoose(second);
		store.unplugLoose(first);
		assertEquals(Set.of(HOST), store.clipHosts());
		store.unplugLoose(second);
		assertTrue(store.clipHosts().isEmpty());
	}

	@Test
	void aDeviceIsForgottenOnlyOnceNoCableHoldsIt() {
		LooseCable cable = new LooseCable(new SocketRef(at(0), 1), Segment.NO_COLOR, List.of(clip()));
		store.putDevice(at(0), speaker());
		store.plugLoose(cable);
		store.forgetAlone(at(0));
		assertNotNull(store.device(at(0)));
		store.unplugLoose(cable);
		store.forgetAlone(at(0));
		assertNull(store.device(at(0)));
	}
}
