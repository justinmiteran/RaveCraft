package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.audio.StreamFormat;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChannelLayoutTest {
	@Test
	void channelsAndBitrate() {
		assertEquals(1, ChannelLayout.MONO.channels());
		assertEquals(2, ChannelLayout.STEREO.channels());
		assertEquals(64_000, ChannelLayout.MONO.bitrate());
		assertEquals(96_000, ChannelLayout.STEREO.bitrate());
		assertEquals(StreamFormat.BITRATE, ChannelLayout.MONO.bitrate());
	}

	@Test
	void idsRoundTripAndUnknownIsMono() {
		for (ChannelLayout layout : ChannelLayout.values()) {
			assertEquals(layout, ChannelLayout.byId(layout.id()));
		}
		assertEquals(ChannelLayout.MONO, ChannelLayout.byId("surround"));
	}

	@Test
	void nextCyclesThroughTheLayouts() {
		assertEquals(ChannelLayout.STEREO, ChannelLayout.MONO.next());
		assertEquals(ChannelLayout.MONO, ChannelLayout.STEREO.next());
	}

	@Test
	void byChannels() {
		assertEquals(Optional.of(ChannelLayout.MONO), ChannelLayout.byChannels(1));
		assertEquals(Optional.of(ChannelLayout.STEREO), ChannelLayout.byChannels(2));
		assertTrue(ChannelLayout.byChannels(0).isEmpty());
		assertTrue(ChannelLayout.byChannels(6).isEmpty());
	}
}
