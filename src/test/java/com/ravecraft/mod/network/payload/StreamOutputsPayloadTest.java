package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;

import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class StreamOutputsPayloadTest {
	private static final UUID SPEAKER = UUID.fromString("0c2f7a91-3b5e-4d18-9a6c-7e1b2d3f4a50");
	private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION,
			Identifier.withDefaultNamespace("overworld"));

	@Test
	void roundTripsTheOutputs() {
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(
				new StreamOutputsNotice.Output(new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, -6.0, 1.8f),
				new StreamOutputsNotice.Output(new BlockPos(-4, 5, 6), SpeakerKind.MOLDED_SUB, OutputChannel.BOTH, 0.0, 0)));
		ByteBuf buf = Unpooled.buffer();
		StreamOutputsPayload.CODEC.encode(buf, payload);
		StreamOutputsPayload decoded = StreamOutputsPayload.CODEC.decode(buf);
		assertEquals(0, buf.readableBytes(), "fully read");
		assertEquals(payload, decoded);
	}

	@Test
	void holdsTheFirstOutputsOnly() {
		List<StreamOutputsNotice.Output> outputs = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			outputs.add(new StreamOutputsNotice.Output(new BlockPos(i, 0, 0), SpeakerKind.RUBBER_SUB, OutputChannel.RIGHT, 0.0, 0));
		}
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, outputs);
		assertEquals(StreamOutputsPayload.MAX_OUTPUTS, payload.outputs().size(), "capped");
		assertEquals(outputs.subList(0, StreamOutputsPayload.MAX_OUTPUTS), payload.outputs(), "the first ones");
	}
}
