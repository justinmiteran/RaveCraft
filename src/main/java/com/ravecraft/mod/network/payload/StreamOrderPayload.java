package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S→C, to the owner of queue entry {@code entryId}: stream it into session {@code sessionId} from {@code positionMs}
 * ({@code start}), or stop that session. The server alone opens sessions. {@code speakerId} names the speaker, whose
 * host ({@link SpeakerHostPayload}) tells the owner where it hears its own stream from. The stream is encoded in
 * {@code layout}.
 */
public record StreamOrderPayload(int sessionId, UUID speakerId, boolean start, UUID entryId, long positionMs, ChannelLayout layout)
		implements CustomPacketPayload {
	public static final Type<StreamOrderPayload> TYPE = new Type<>(RaveCraft.id("stream_order"));
	public static final StreamCodec<ByteBuf, StreamOrderPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StreamOrderPayload::sessionId,
			UUIDUtil.STREAM_CODEC, StreamOrderPayload::speakerId,
			ByteBufCodecs.BOOL, StreamOrderPayload::start,
			UUIDUtil.STREAM_CODEC, StreamOrderPayload::entryId,
			ByteBufCodecs.VAR_LONG, StreamOrderPayload::positionMs,
			ByteBufCodecs.VAR_INT.map(StreamOrderPayload::layoutOf, ChannelLayout::ordinal), StreamOrderPayload::layout,
			StreamOrderPayload::new);

	/** The layout of ordinal {@code ordinal}, mono when it names none. */
	private static ChannelLayout layoutOf(int ordinal) {
		ChannelLayout[] all = ChannelLayout.values();
		return ordinal >= 0 && ordinal < all.length ? all[ordinal] : ChannelLayout.MONO;
	}

	@Override
	public Type<StreamOrderPayload> type() {
		return TYPE;
	}
}
