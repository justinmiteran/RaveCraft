package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.ChainPlace;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.core.cable.Segment;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class NetworkViewPayloadTest {
	private static void roundTrip(NetworkViewPayload payload) {
		ByteBuf buf = Unpooled.buffer();
		NetworkViewPayload.CODEC.encode(buf, payload);
		assertEquals(payload, NetworkViewPayload.CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void clearRoundTrips() {
		roundTrip(NetworkViewPayload.CLEAR);
	}

	@Test
	void viewRoundTrips() {
		List<NetworkViewPayload.Entry> devices = List.of(
				new NetworkViewPayload.Entry(new BlockPos(1, 64, 2), "block.ravecraft.media_player", 0, true,
						ChainPlace.NONE),
				new NetworkViewPayload.Entry(new BlockPos(-5, 65, 9), "block.ravecraft.molded_top", 1, false,
						new ChainPlace(2, 1)));
		List<Clip> clips = List.of(new Clip(new DevicePos(3, 64, -9), ClipFace.WEST, new Vec(2.9375, 64.5, -8.5)),
				new Clip(new DevicePos(4, 65, -9), ClipFace.DOWN, new Vec(4.5, 64.9375, -8.25)));
		List<NetworkSnapshot.Wire> wires = List.of(
				new NetworkSnapshot.Wire(new Vec(1.5, 64.5, 2.5), clips, Optional.of(new Vec(-4.5, 65.5, 9.5)), 0xB02E26,
						new ChainPlace(2, 1)),
				new NetworkSnapshot.Wire(new Vec(1.5, 64.5, 2.5), List.of(), Optional.empty(), Segment.NO_COLOR,
						ChainPlace.NONE));
		NetworkSnapshot.Summary summary = new NetworkSnapshot.Summary(true, 1, 1, 12, false);
		roundTrip(new NetworkViewPayload(Optional.of(new NetworkViewPayload.View(devices, wires, summary))));
	}

	@Test
	void tooManyDevicesFailEncoding() {
		List<NetworkViewPayload.Entry> devices = new ArrayList<>();
		for (int i = 0; i <= NetworkSnapshot.MAX_DEVICES; i++) {
			devices.add(new NetworkViewPayload.Entry(new BlockPos(i, 64, 0), "block.ravecraft.molded_top", i, false,
					ChainPlace.NONE));
		}
		NetworkViewPayload payload = new NetworkViewPayload(Optional.of(new NetworkViewPayload.View(devices, List.of(),
				new NetworkSnapshot.Summary(false, 65, 0, 0, true))));
		assertThrows(EncoderException.class, () -> NetworkViewPayload.CODEC.encode(Unpooled.buffer(), payload));
	}
}
