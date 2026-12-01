package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S→C, to a player and those who see them: the cable hanging from their hand, or nothing when they hold none any more.
 *
 * @param playerEntityId the network id of the player
 * @param start where the cable starts, or nothing
 */
public record CablePendingPayload(int playerEntityId, Optional<Start> start) implements CustomPacketPayload {
	private static final StreamCodec<ByteBuf, Start> START = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Start::pos,
			ByteBufCodecs.VAR_INT, Start::socket,
			ByteBufCodecs.INT, Start::color,
			Start::new);

	public static final Type<CablePendingPayload> TYPE = new Type<>(RaveCraft.id("cable_pending"));
	public static final StreamCodec<ByteBuf, CablePendingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CablePendingPayload::playerEntityId,
			ByteBufCodecs.optional(START), CablePendingPayload::start,
			CablePendingPayload::new);

	/**
	 * Where a cable starts.
	 *
	 * @param pos the device
	 * @param socket its socket
	 * @param color the colour of the cable, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 */
	public record Start(BlockPos pos, int socket, int color) {
		/** Keeps an immutable copy of the position. */
		public Start {
			pos = pos.immutable();
		}
	}

	@Override
	public Type<CablePendingPayload> type() {
		return TYPE;
	}
}
