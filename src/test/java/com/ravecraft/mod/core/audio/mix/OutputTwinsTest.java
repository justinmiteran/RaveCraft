package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.mix.OutputTwins.Output;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OutputTwinsTest {
	private static final OutputKey FIRST = new OutputKey(1, 0);
	private static final OutputKey SECOND = new OutputKey(2, 0);
	private static final Set<DevicePos> ROOM = Set.of(new DevicePos(0, 0, 0), new DevicePos(0, 1, 0));
	private static final Set<DevicePos> HALL = Set.of(new DevicePos(9, 0, 0));

	private static Output output(OutputKey key, Set<DevicePos> speakers, boolean leaving, boolean held) {
		return new Output(key, SpeakerKind.PARTY, speakers, leaving, held);
	}

	@Test
	void sameSpeakersShareOneCarrier() {
		assertEquals(List.of(List.of(FIRST, SECOND)), OutputTwins.of(
				List.of(output(SECOND, ROOM, false, false), output(FIRST, ROOM, false, false))));
	}

	@Test
	void otherSpeakersStayAlone() {
		assertEquals(List.of(List.of(FIRST), List.of(SECOND)), OutputTwins.of(
				List.of(output(FIRST, ROOM, false, false), output(SECOND, HALL, false, false))));
	}

	@Test
	void anotherKindIsNotATwin() {
		assertEquals(2, OutputTwins.of(List.of(output(FIRST, ROOM, false, false),
				new Output(SECOND, SpeakerKind.PORTABLE, ROOM, false, false))).size());
	}

	@Test
	void twoOutputsOfOneSessionAreNeverTwins() {
		assertEquals(2, OutputTwins.of(List.of(output(FIRST, ROOM, false, false),
				output(new OutputKey(1, 1), ROOM, false, false))).size());
	}

	@Test
	void aLeavingOutputIsNotATwinOfAStayingOne() {
		assertEquals(2, OutputTwins.of(
				List.of(output(FIRST, ROOM, true, false), output(SECOND, ROOM, false, false))).size());
	}

	@Test
	void theHolderCarries() {
		assertEquals(List.of(List.of(SECOND, FIRST)), OutputTwins.of(
				List.of(output(FIRST, ROOM, false, false), output(SECOND, ROOM, false, true))));
	}

	@Test
	void aTwinTakesOverWhenTheCarrierLeaves() {
		OutputKey third = new OutputKey(3, 0);
		List<Output> both = List.of(output(FIRST, ROOM, false, false), output(SECOND, ROOM, false, true),
				output(third, ROOM, false, false));
		assertEquals(List.of(List.of(SECOND, FIRST, third)), OutputTwins.of(both));
		assertEquals(List.of(List.of(FIRST, third)), OutputTwins.of(List.of(both.getFirst(), both.getLast())));
	}

	@Test
	void theSourceOfACarrierThatWentAwayIsTaken() {
		assertTrue(OutputTwins.takesOver(false, false, false, false));
		assertTrue(OutputTwins.takesOver(false, true, true, false));
		assertFalse(OutputTwins.takesOver(false, true, false, false));
	}

	@Test
	void twinsThatFadeOutTogetherKeepTheirCarrier() {
		assertFalse(OutputTwins.takesOver(true, true, true, false));
	}

	@Test
	void aTwinFadingOutNeverRevivesACarrierAlreadySilent() {
		assertFalse(OutputTwins.takesOver(true, false, true, true));
	}
}
