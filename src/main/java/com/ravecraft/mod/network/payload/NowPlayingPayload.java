package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.world.audio.NowPlayingNotice;
import com.ravecraft.mod.core.queue.QueueEntry;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S→C, once per session and player: what session {@code sessionId} of speaker {@code speakerId} plays, and who
 * added it. Sent to the streaming owner when it starts and to each listener before its first relayed chunk.
 */
public record NowPlayingPayload(int sessionId, UUID speakerId, UUID entryId, String title, String ownerName)
		implements CustomPacketPayload {
	public static final Type<NowPlayingPayload> TYPE = new Type<>(RaveCraft.id("now_playing"));
	public static final StreamCodec<ByteBuf, NowPlayingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, NowPlayingPayload::sessionId,
			UUIDUtil.STREAM_CODEC, NowPlayingPayload::speakerId,
			UUIDUtil.STREAM_CODEC, NowPlayingPayload::entryId,
			ByteBufCodecs.stringUtf8(QueueEntry.MAX_TITLE), NowPlayingPayload::title,
			ByteBufCodecs.stringUtf8(QueueEntry.MAX_OWNER_NAME), NowPlayingPayload::ownerName,
			NowPlayingPayload::new);

	/**
	 * The packet of {@code notice}, whose title and owner name {@link QueueEntry} already capped.
	 *
	 * @param notice what a session plays
	 * @return the packet
	 */
	public static NowPlayingPayload of(NowPlayingNotice notice) {
		return new NowPlayingPayload(notice.sessionId(), notice.speakerId(), notice.entryId(), notice.title(),
				notice.ownerName());
	}

	@Override
	public Type<NowPlayingPayload> type() {
		return TYPE;
	}
}
