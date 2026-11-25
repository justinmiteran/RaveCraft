package com.ravecraft.mod.network.payload;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.Segment;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
		roundTrip(new CablePendingPayload(7, Optional.of(new CablePendingPayload.Start(pos, 1, 0xB02E26))));
		roundTrip(new CablePendingPayload(7, Optional.of(new CablePendingPayload.Start(pos, 0, Segment.NO_COLOR))));
	}
}
