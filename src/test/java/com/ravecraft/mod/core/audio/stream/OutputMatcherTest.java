package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.stream.OutputMatcher.Placed;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class OutputMatcherTest {
	private static final SpeakerPlace A = new SpeakerPlace(new DevicePos(0, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH);
	private static final SpeakerPlace B = new SpeakerPlace(new DevicePos(5, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH);

	@Test
	void keepsTheKeysOfSpeakersInPlace() {
		assertEquals(List.of(new Placed(4, B), new Placed(7, A)),
				OutputMatcher.match(List.of(new Placed(7, A), new Placed(4, B)), List.of(B, A)));
	}

	@Test
	void aRaisedTopKeepsItsKey() {
		SpeakerPlace up = new SpeakerPlace(new DevicePos(0, 1, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH);
		assertEquals(List.of(new Placed(7, up)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(up)));
	}

	@Test
	void anotherModelOrPlaceGetsAFreshKey() {
		SpeakerPlace sub = new SpeakerPlace(new DevicePos(0, 1, 0), SpeakerKind.RUBBER_SUB, OutputChannel.BOTH);
		assertEquals(List.of(new Placed(8, sub)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(sub)));
		assertEquals(List.of(new Placed(7, A), new Placed(8, B)), OutputMatcher.match(List.of(new Placed(7, A)), List.of(A, B)));
	}

	@Test
	void theFirstOutputsStartAtZero() {
		assertEquals(List.of(new Placed(0, A), new Placed(1, B)), OutputMatcher.match(List.of(), List.of(A, B)));
	}
}
