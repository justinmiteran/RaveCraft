package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.world.cable.NetworkView;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;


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
		List<NetworkView.Entry> devices = List.of(
				new NetworkView.Entry(new BlockPos(1, 64, 2), "block.ravecraft.media_player", 0, true,
						ChainPlace.NONE, false, true, false, Mute.NONE),
				new NetworkView.Entry(new BlockPos(3, 64, 2), "block.ravecraft.compact_amplifier", 0, false,
						ChainPlace.NONE, true, false, false, Mute.NONE),
				new NetworkView.Entry(new BlockPos(-5, 65, 9), "block.ravecraft.molded_top", 0, false,
						ChainPlace.NONE, false, false, true, Mute.NO_AMP));
		List<Clip> clips = List.of(new Clip(new DevicePos(3, 64, -9), ClipFace.WEST, new Vec(2.9375, 64.5, -8.5)),
				new Clip(new DevicePos(4, 65, -9), ClipFace.DOWN, new Vec(4.5, 64.9375, -8.25)));
		List<NetworkSnapshot.Wire> wires = List.of(
				new NetworkSnapshot.Wire(new Vec(1.5, 64.5, 2.5), clips, Optional.of(new Vec(-4.5, 65.5, 9.5)), 0xB02E26,
						new ChainPlace(2, 1)),
				new NetworkSnapshot.Wire(new Vec(1.5, 64.5, 2.5), List.of(), Optional.empty(), Segment.NO_COLOR,
						ChainPlace.NONE));
		NetworkSnapshot.Summary summary = new NetworkSnapshot.Summary(true, 1, 1, 2, 0, 1, 1, 12, false);
		roundTrip(new NetworkViewPayload(Optional.of(new NetworkView(devices, wires, summary))));
	}

	@Test
	void tooManyDevicesFailEncoding() {
		List<NetworkView.Entry> devices = new ArrayList<>();
		for (int i = 0; i <= NetworkSnapshot.MAX_DEVICES; i++) {
			devices.add(new NetworkView.Entry(new BlockPos(i, 64, 0), "block.ravecraft.molded_top", i, false,
					ChainPlace.NONE, false, false, false, Mute.NONE));
		}
		NetworkViewPayload payload = new NetworkViewPayload(Optional.of(new NetworkView(devices, List.of(),
				new NetworkSnapshot.Summary(false, 65, 0, 0, 0, 0, 0, 0, true))));
		assertThrows(EncoderException.class, () -> NetworkViewPayload.CODEC.encode(Unpooled.buffer(), payload));
	}
}
