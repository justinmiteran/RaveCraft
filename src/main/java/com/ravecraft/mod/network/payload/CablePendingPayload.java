package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.Segment;
import io.netty.buffer.ByteBuf;
import java.util.List;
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
	private static final StreamCodec<ByteBuf, ClipFace> FACE = ByteBufCodecs.idMapper(
			id -> ClipFace.values()[Math.floorMod(id, ClipFace.values().length)], ClipFace::ordinal);
	private static final StreamCodec<ByteBuf, Vec> VEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Vec::x,
			ByteBufCodecs.DOUBLE, Vec::y,
			ByteBufCodecs.DOUBLE, Vec::z,
			Vec::new);
	private static final StreamCodec<ByteBuf, Clip> CLIP = StreamCodec.composite(
			BlockPos.STREAM_CODEC.map(CableDevice::pos, CableDevice::blockPos), Clip::host,
			FACE, Clip::face,
			VEC, Clip::spot,
			Clip::new);
	private static final StreamCodec<ByteBuf, Start> START = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Start::pos,
			ByteBufCodecs.VAR_INT, Start::socket,
			ByteBufCodecs.INT, Start::color,
			CLIP.apply(ByteBufCodecs.list(Segment.MAX_CLIPS)), Start::clips,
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
	 * @param clips the clips laid so far, at most {@link Segment#MAX_CLIPS}
	 */
	public record Start(BlockPos pos, int socket, int color, List<Clip> clips) {
		/** Keeps an immutable copy of the position. */
		public Start {
			pos = pos.immutable();
			clips = List.copyOf(clips);
		}
	}

	@Override
	public Type<CablePendingPayload> type() {
		return TYPE;
	}
}
