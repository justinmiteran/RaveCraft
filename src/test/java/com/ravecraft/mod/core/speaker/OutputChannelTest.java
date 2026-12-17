package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class OutputChannelTest {
	@Test
	void ruleRows() {
		assertEquals(OutputChannel.BOTH, OutputChannel.of(ChannelLayout.MONO, 0, SpeakerKind.RUBBER_TOP));
		assertEquals(OutputChannel.BOTH, OutputChannel.of(ChannelLayout.MONO, 1, SpeakerKind.MOLDED_TOP));
		assertEquals(OutputChannel.LEFT, OutputChannel.of(ChannelLayout.STEREO, 0, SpeakerKind.RUBBER_TOP));
		assertEquals(OutputChannel.RIGHT, OutputChannel.of(ChannelLayout.STEREO, 1, SpeakerKind.MOLDED_TOP));
		assertEquals(OutputChannel.LEFT, OutputChannel.of(ChannelLayout.STEREO, 0, SpeakerKind.RUBBER_SUB));
		assertEquals(OutputChannel.RIGHT, OutputChannel.of(ChannelLayout.STEREO, 1, SpeakerKind.MOLDED_SUB));
		assertEquals(OutputChannel.BOTH, OutputChannel.of(ChannelLayout.STEREO, 0, SpeakerKind.PORTABLE));
		assertEquals(OutputChannel.BOTH, OutputChannel.of(ChannelLayout.STEREO, 0, SpeakerKind.PARTY));
	}

	@Test
	void indices() {
		assertEquals(0, OutputChannel.LEFT.index());
		assertEquals(1, OutputChannel.RIGHT.index());
		assertEquals(-1, OutputChannel.BOTH.index());
	}

	@Test
	void badSocketThrows() {
		assertThrows(IllegalArgumentException.class, () -> OutputChannel.of(ChannelLayout.STEREO, 2, SpeakerKind.RUBBER_TOP));
	}

	@Test
	void theHomeSubPlaysBothChannelsAndTheOthersTheirSocket() {
		assertEquals(OutputChannel.BOTH, OutputChannel.of(ChannelLayout.STEREO, 1, SpeakerKind.HOME_SUB));
		assertEquals(OutputChannel.RIGHT, OutputChannel.of(ChannelLayout.STEREO, 1, SpeakerKind.BOOKSHELF));
		assertEquals(OutputChannel.LEFT, OutputChannel.of(ChannelLayout.STEREO, 0, SpeakerKind.TOWER));
	}
}
