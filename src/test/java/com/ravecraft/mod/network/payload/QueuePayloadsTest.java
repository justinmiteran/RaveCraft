package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import com.ravecraft.mod.world.audio.SpeakerState;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ravecraft.mod.core.queue.RepeatMode;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

class QueuePayloadsTest {
	private static final UUID SPEAKER = UUID.fromString("8a3c1f52-0d7e-4b6a-9c21-5e4f7a6b3d10");

	private static <T> T roundTrip(StreamCodec<ByteBuf, T> codec, T value) {
		ByteBuf buf = Unpooled.buffer();
		codec.encode(buf, value);
		T decoded = codec.decode(buf);
		assertEquals(0, buf.readableBytes(), "fully read");
		return decoded;
	}

	private static List<SpeakerCommands.NewEntry> newEntries(int count) {
		List<SpeakerCommands.NewEntry> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new SpeakerCommands.NewEntry(UUID.randomUUID(), "track " + i));
		}
		return list;
	}

	private static List<SpeakerState.Entry> stateEntries(int count) {
		List<SpeakerState.Entry> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new SpeakerState.Entry(UUID.randomUUID(), "Alex", "track " + i, i % 2 == 0, 1000L * i));
		}
		return list;
	}

	@Test
	void queueAddRoundTrips() {
		QueueAddPayload payload = new QueueAddPayload(SPEAKER, newEntries(50));
		assertEquals(payload, roundTrip(QueueAddPayload.CODEC, payload));
	}

	@Test
	void commandRoundTrips() {
		for (SpeakerCommands.Command command : SpeakerCommands.Command.values()) {
			SpeakerCommandPayload payload = new SpeakerCommandPayload(SPEAKER, command, Optional.of(UUID.randomUUID()));
			assertEquals(payload, roundTrip(SpeakerCommandPayload.CODEC, payload));
		}
		SpeakerCommandPayload noEntry = new SpeakerCommandPayload(SPEAKER, SpeakerCommands.Command.PLAY, Optional.empty());
		assertEquals(noEntry, roundTrip(SpeakerCommandPayload.CODEC, noEntry));
	}

	@Test
	void watchRoundTrips() {
		SpeakerWatchPayload payload = new SpeakerWatchPayload(SPEAKER, true);
		assertEquals(payload, roundTrip(SpeakerWatchPayload.CODEC, payload));
	}

	@Test
	void stateRoundTrips() {
		SpeakerStatePayload payload = new SpeakerStatePayload(SPEAKER, true, Optional.of(UUID.randomUUID()), 90_000L, stateEntries(200),
				RepeatMode.ALL, false, 70, true, -1, Optional.empty());
		assertEquals(payload, roundTrip(SpeakerStatePayload.CODEC, payload));
	}

	@Test
	void streamOrderRoundTrips() {
		UUID speaker = UUID.randomUUID();
		StreamOrderPayload payload = new StreamOrderPayload(12, speaker, true, UUID.randomUUID(), 61_250L, ChannelLayout.STEREO);
		StreamOrderPayload read = roundTrip(StreamOrderPayload.CODEC, payload);
		assertEquals(payload, read);
		assertEquals(speaker, read.speakerId());
		assertEquals(ChannelLayout.STEREO, read.layout());
	}

	@Test
	void streamResultRoundTrips() {
		StreamResultPayload payload = new StreamResultPayload(42);
		assertEquals(payload, roundTrip(StreamResultPayload.CODEC, payload));
	}

	@Test
	void trackRemovedRoundTrips() {
		TrackRemovedPayload payload = new TrackRemovedPayload("My Song");
		assertEquals(payload, roundTrip(TrackRemovedPayload.CODEC, payload));
	}

	@Test
	void queueAddOver50Throws() {
		assertEquals(50, QueueAddPayload.MAX_ENTRIES);
		assertThrows(RuntimeException.class,
				() -> QueueAddPayload.CODEC.encode(Unpooled.buffer(), new QueueAddPayload(SPEAKER, newEntries(51))));
	}

	@Test
	void stateOver200IsCapped() {
		assertEquals(200, SpeakerStatePayload.MAX_ENTRIES);
		assertEquals(200, new SpeakerStatePayload(SPEAKER, false, Optional.empty(), 0, stateEntries(201),
				RepeatMode.ALL, false, 70, true, -1, Optional.empty()).entries().size());
	}

	@Test
	void commandWithBadOrdinalThrowsOnDecode() {
		ByteBuf buf = Unpooled.buffer();
		UUIDUtil.STREAM_CODEC.encode(buf, SPEAKER);
		VarInt.write(buf, 99);
		buf.writeBoolean(false);
		assertThrows(RuntimeException.class, () -> SpeakerCommandPayload.CODEC.decode(buf));
	}

	@Test
	void titleOver128Throws() {
		List<SpeakerCommands.NewEntry> entries = List.of(new SpeakerCommands.NewEntry(UUID.randomUUID(), "x".repeat(129)));
		assertThrows(RuntimeException.class,
				() -> QueueAddPayload.CODEC.encode(Unpooled.buffer(), new QueueAddPayload(SPEAKER, entries)));
		assertThrows(RuntimeException.class,
				() -> TrackRemovedPayload.CODEC.encode(Unpooled.buffer(), new TrackRemovedPayload("x".repeat(129))));
	}
}
