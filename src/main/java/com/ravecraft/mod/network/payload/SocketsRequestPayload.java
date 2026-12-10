package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C→S: the player's sockets popup asks what the sockets of the block at {@code pos} carry.
 *
 * @param pos the amplifier or media player
 */
public record SocketsRequestPayload(BlockPos pos) implements CustomPacketPayload {
	public static final Type<SocketsRequestPayload> TYPE = new Type<>(RaveCraft.id("sockets_request"));
	public static final StreamCodec<ByteBuf, SocketsRequestPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SocketsRequestPayload::pos,
			SocketsRequestPayload::new);

	@Override
	public Type<SocketsRequestPayload> type() {
		return TYPE;
	}
}
