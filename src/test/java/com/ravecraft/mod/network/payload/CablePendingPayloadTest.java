package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.world.cable.PendingStart;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;


class CablePendingPayloadTest {
	private static void roundTrip(CablePendingPayload payload) {
		ByteBuf buf = Unpooled.buffer();
		CablePendingPayload.CODEC.encode(buf, payload);
		assertEquals(payload, CablePendingPayload.CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void roundTrips() {
		BlockPos pos = new BlockPos(-12, 70, 4096);
		roundTrip(new CablePendingPayload(7, Optional.empty()));
		roundTrip(new CablePendingPayload(7, Optional.of(new PendingStart(pos, 1, 0xB02E26, List.of()))));
		roundTrip(new CablePendingPayload(7, Optional.of(new PendingStart(pos, 0, Segment.NO_COLOR, List.of()))));
	}

	@Test
	void clipsRoundTrip() {
		List<Clip> clips = List.of(new Clip(new DevicePos(3, 64, -9), ClipFace.WEST, new Vec(2.9375, 64.5, -8.5)),
				new Clip(new DevicePos(4, 65, -9), ClipFace.DOWN, new Vec(4.5, 64.9375, -8.25)));
		roundTrip(new CablePendingPayload(7,
				Optional.of(new PendingStart(new BlockPos(1, 2, 3), 0, 0xB02E26, clips))));
	}
}
