package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.world.cable.PendingStart;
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
public record CablePendingPayload(int playerEntityId, Optional<PendingStart> start) implements CustomPacketPayload {
	private static final StreamCodec<ByteBuf, ClipFace> FACE = ByteBufCodecs.idMapper(
			id -> ClipFace.values()[Math.floorMod(id, ClipFace.values().length)], ClipFace::ordinal);
	static final StreamCodec<ByteBuf, Vec> VEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Vec::x,
			ByteBufCodecs.DOUBLE, Vec::y,
			ByteBufCodecs.DOUBLE, Vec::z,
			Vec::new);
	static final StreamCodec<ByteBuf, Clip> CLIP = StreamCodec.composite(
			BlockPos.STREAM_CODEC.map(CableDevice::pos, CableDevice::blockPos), Clip::host,
			FACE, Clip::face,
			VEC, Clip::spot,
			Clip::new);
	private static final StreamCodec<ByteBuf, PendingStart> START = StreamCodec.composite(
			BlockPos.STREAM_CODEC, PendingStart::pos,
			ByteBufCodecs.VAR_INT, PendingStart::socket,
			ByteBufCodecs.INT, PendingStart::color,
			CLIP.apply(ByteBufCodecs.list(Segment.MAX_CLIPS)), PendingStart::clips,
			PendingStart::new);

	public static final Type<CablePendingPayload> TYPE = new Type<>(RaveCraft.id("cable_pending"));
	public static final StreamCodec<ByteBuf, CablePendingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CablePendingPayload::playerEntityId,
			ByteBufCodecs.optional(START), CablePendingPayload::start,
			CablePendingPayload::new);

	@Override
	public Type<CablePendingPayload> type() {
		return TYPE;
	}
}
