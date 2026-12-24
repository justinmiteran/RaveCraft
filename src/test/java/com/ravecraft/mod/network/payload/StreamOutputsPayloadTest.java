package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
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
				new StreamOutputsNotice.Output(new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, -6.0, 1.8f, List.of(), ProcessorBand.NONE, Facing4.NORTH),
				new StreamOutputsNotice.Output(new BlockPos(-4, 5, 6), SpeakerKind.MOLDED_SUB, OutputChannel.BOTH, 0.0, 0, List.of(), ProcessorBand.NONE, Facing4.NORTH)));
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
			outputs.add(new StreamOutputsNotice.Output(new BlockPos(i, 0, 0), SpeakerKind.RUBBER_SUB, OutputChannel.RIGHT, 0.0, 0, List.of(), ProcessorBand.NONE, Facing4.NORTH));
		}
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, outputs);
		assertEquals(StreamOutputsPayload.MAX_OUTPUTS, payload.outputs().size(), "capped");
		assertEquals(outputs.subList(0, StreamOutputsPayload.MAX_OUTPUTS), payload.outputs(), "the first ones");
	}

	private static final Hop HOP = new Hop(new DevicePos(1, 2, 3), 1, 0, true, HopOut.AUX, new DevicePos(0, 2, 3), 2, 1, List.of());
	private static final RoutedPath PATH = new RoutedPath(OutputChannel.LEFT,
			List.of(HOP, new Hop(new DevicePos(9, 2, 3), 0, 1, false, HopOut.MASTER_R, new DevicePos(8, 2, 3), 0, 0, List.of())));

	private static StreamOutputsPayload roundTrip(StreamOutputsPayload payload) {
		ByteBuf buf = Unpooled.buffer();
		StreamOutputsPayload.CODEC.encode(buf, payload);
		StreamOutputsPayload decoded = StreamOutputsPayload.CODEC.decode(buf);
		assertEquals(0, buf.readableBytes(), "fully read");
		return decoded;
	}

	@Test
	void pathsRoundTrip() {
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(new StreamOutputsNotice.Output(
				new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0, List.of(PATH), ProcessorBand.NONE, Facing4.NORTH)));
		assertEquals(payload, roundTrip(payload));
	}

	@Test
	void facingsRoundTrip() {
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(
				new StreamOutputsNotice.Output(new BlockPos(1, 2, 3), SpeakerKind.RAVE_SUB, OutputChannel.BOTH, 0.0, 0,
						List.of(), ProcessorBand.NONE, Facing4.EAST),
				new StreamOutputsNotice.Output(new BlockPos(2, 2, 3), SpeakerKind.RAVE_SUB, OutputChannel.BOTH, 0.0, 0,
						List.of(), ProcessorBand.NONE, Facing4.WEST)));
		assertEquals(List.of(Facing4.EAST, Facing4.WEST),
				roundTrip(payload).outputs().stream().map(StreamOutputsNotice.Output::facing).toList());
	}

	@Test
	void anUnknownFacingIsRejected() {
		ByteBuf buf = Unpooled.buffer();
		StreamOutputsPayload.OUTPUT_CODEC.encode(buf, new StreamOutputsNotice.Output(new BlockPos(1, 2, 3),
				SpeakerKind.RAVE_SUB, OutputChannel.BOTH, 0.0, 0, List.of(), ProcessorBand.NONE, Facing4.NORTH));
		// The facing is the last byte.
		buf.setByte(buf.writerIndex() - 1, Facing4.values().length);
		assertThrows(DecoderException.class, () -> StreamOutputsPayload.OUTPUT_CODEC.decode(buf));
	}

	@Test
	void bandsRoundTrip() {
		ProcessorBand band = new ProcessorBand(new DevicePos(-7, 64, 9), 3, 0, 18_000, -30, true, true, -4.5);
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(
				new StreamOutputsNotice.Output(new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0,
						List.of(), band, Facing4.NORTH),
				new StreamOutputsNotice.Output(new BlockPos(2, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0,
						List.of(), ProcessorBand.NONE, Facing4.NORTH)));
		assertEquals(payload, roundTrip(payload));
	}

	@Test
	void aSilentBandGainRoundTrips() {
		ProcessorBand band = new ProcessorBand(new DevicePos(1, 2, 3), 0, 0, 0, -3, true, false, Double.NEGATIVE_INFINITY);
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(new StreamOutputsNotice.Output(
				new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH, 0.0, 0, List.of(), band, Facing4.NORTH)));
		assertEquals(payload, roundTrip(payload));
	}

	@Test
	void pathsAreCappedPerPacket() {
		List<StreamOutputsNotice.Output> outputs = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			outputs.add(new StreamOutputsNotice.Output(new BlockPos(i, 0, 0), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH,
					0.0, 0, java.util.Collections.nCopies(16, PATH), ProcessorBand.NONE, Facing4.NORTH));
		}
		StreamOutputsPayload decoded = roundTrip(new StreamOutputsPayload(SPEAKER, OVERWORLD, outputs));
		assertEquals(StreamOutputsPayload.MAX_PATHS,
				decoded.outputs().stream().mapToInt(output -> output.paths().size()).sum(), "capped in total");
		assertEquals(40, decoded.outputs().size(), "every output kept");
	}

	@Test
	void aMatrixHopKeepsItsTable() {
		List<DevicePos> table = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			table.add(new DevicePos(i, 2, 3));
		}
		RoutedPath path = new RoutedPath(OutputChannel.LEFT, List.of(
				new Hop(table.getFirst(), 1, 0, true, HopOut.MATRIX_R, table.get(3), 0, -1, table)));
		StreamOutputsPayload payload = new StreamOutputsPayload(SPEAKER, OVERWORLD, List.of(new StreamOutputsNotice.Output(
				new BlockPos(1, 2, 3), SpeakerKind.RUBBER_TOP, OutputChannel.LEFT, 0.0, 0, List.of(path), ProcessorBand.NONE, Facing4.NORTH)));
		assertEquals(payload, roundTrip(payload));
	}

	/** Minecraft refuses a larger packet to a client. */
	private static final int MAX_BYTES = 1 << 20;

	@Test
	void theFullestPayloadFits() {
		List<DevicePos> table = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			table.add(new DevicePos(i, 2, 3));
		}
		Hop hop = new Hop(table.getFirst(), 1, 0, true, HopOut.MATRIX_R, table.get(3), 0, -1, table);
		RoutedPath path = new RoutedPath(OutputChannel.LEFT, java.util.Collections.nCopies(4, hop));
		List<StreamOutputsNotice.Output> outputs = new ArrayList<>();
		for (int i = 0; i < StreamOutputsPayload.MAX_OUTPUTS; i++) {
			outputs.add(new StreamOutputsNotice.Output(new BlockPos(i, 0, 0), SpeakerKind.RUBBER_TOP,
					OutputChannel.BOTH, 0.0, 0, java.util.Collections.nCopies(16, path), ProcessorBand.NONE, Facing4.NORTH));
		}
		ByteBuf buf = Unpooled.buffer();
		StreamOutputsPayload.CODEC.encode(buf, new StreamOutputsPayload(SPEAKER, OVERWORLD, outputs));
		assertTrue(buf.readableBytes() < MAX_BYTES, buf.readableBytes() + " bytes");
	}
}
