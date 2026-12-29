package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.sockets.Channel;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.PeerKind;
import com.ravecraft.mod.core.sockets.Setting;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.core.sockets.SocketWarning;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SocketsPayloadTest {
	@Test
	void roundTrips() {
		SocketLine linked = new SocketLine(2, true, new Peer.Linked(PeerKind.TOP, 3, 0xFFB02E26, true),
				Channel.LEFT, List.of(SocketWarning.AMP_OFF, SocketWarning.FED_TWICE),
				new ChannelLoad(450, 400, LoadState.CLIPPING));
		SocketLine free = new SocketLine(3, false, new Peer.Free(), Channel.NONE, List.of(), ChannelLoad.NONE);
		SocketsPayload payload = new SocketsPayload(new BlockPos(1, 2, 3), List.of(new SocketReport(Setting.PARALLEL,
				List.of(linked, free)), new SocketReport(Setting.STEREO, List.of())));
		ByteBuf buf = Unpooled.buffer();
		SocketsPayload.CODEC.encode(buf, payload);
		assertEquals(payload, SocketsPayload.CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void requestRoundTrips() {
		SocketsRequestPayload payload = new SocketsRequestPayload(new BlockPos(-4, 70, 9));
		ByteBuf buf = Unpooled.buffer();
		SocketsRequestPayload.CODEC.encode(buf, payload);
		assertEquals(payload, SocketsRequestPayload.CODEC.decode(buf));
	}

	@Test
	void aBlockWithEverySocketItCanShowFitsThePacket() {
		for (MixerModel model : MixerModel.values()) {
			for (boolean master : new boolean[] {true, false}) {
				List<SocketLine> lines = IntStream.range(0, model.plan().size()).filter(socket -> model.active(socket, master))
						.mapToObj(socket -> new SocketLine(socket, false, new Peer.Free(), Channel.NONE, List.of(),
								ChannelLoad.NONE)).toList();
				SocketsPayload payload = new SocketsPayload(new BlockPos(1, 2, 3),
						List.of(new SocketReport(Setting.STEREO, lines)));
				ByteBuf buf = Unpooled.buffer();
				SocketsPayload.CODEC.encode(buf, payload);
				assertEquals(payload, SocketsPayload.CODEC.decode(buf));
			}
		}
	}

	@Test
	void aFestivalAmpFitsThePacket() {
		List<SocketLine> lines = IntStream.range(0, 2 * AmpSettings.MAX_CHANNELS).mapToObj(socket -> new SocketLine(socket,
				false, new Peer.Free(), Channel.NONE, List.of(), ChannelLoad.NONE)).toList();
		SocketsPayload payload = new SocketsPayload(new BlockPos(1, 2, 3),
				List.of(new SocketReport(List.of(Setting.STEREO, Setting.BRIDGED), lines)));
		ByteBuf buf = Unpooled.buffer();
		SocketsPayload.CODEC.encode(buf, payload);
		assertEquals(payload, SocketsPayload.CODEC.decode(buf));
	}
}
