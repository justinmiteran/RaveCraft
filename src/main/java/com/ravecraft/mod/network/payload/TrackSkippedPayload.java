package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S→C, to the owner only: their track {@code title} was skipped because it could not be read. */
public record TrackSkippedPayload(String title) implements CustomPacketPayload {
	public static final Type<TrackSkippedPayload> TYPE = new Type<>(RaveCraft.id("track_skipped"));
	public static final StreamCodec<ByteBuf, TrackSkippedPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(128), TrackSkippedPayload::title,
			TrackSkippedPayload::new);

	@Override
	public Type<TrackSkippedPayload> type() {
		return TYPE;
	}
}
