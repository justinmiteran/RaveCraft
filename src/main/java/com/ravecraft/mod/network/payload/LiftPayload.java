package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.HoistRules;
import com.ravecraft.mod.world.LiftNotice;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;

/**
 * S→C, to the players who see it: a tripod or a chain hoist moved, and its blocks are to be drawn gliding.
 *
 * @param notice what moved
 */
public record LiftPayload(LiftNotice notice) implements CustomPacketPayload {
	/** The whole chain, the block of it that goes into the motor, the bumper and its speakers. */
	private static final int MAX_PIECES = HoistRules.MAX_CHAIN + 2 + ColumnRules.MAX_BLOCKS;
	private static final StreamCodec<ByteBuf, Role> ROLE = ByteBufCodecs.idMapper(
			id -> Role.values()[Math.floorMod(id, Role.values().length)], Role::ordinal);
	private static final StreamCodec<ByteBuf, Piece> PIECE = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Piece::pos,
			ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), Piece::state,
			ROLE, Piece::role,
			Piece::new);

	public static final Type<LiftPayload> TYPE = new Type<>(RaveCraft.id("lift"));
	public static final StreamCodec<ByteBuf, LiftPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, LiftNotice::down,
			PIECE.apply(ByteBufCodecs.list(MAX_PIECES)), LiftNotice::pieces,
			LiftNotice::new).map(LiftPayload::new, LiftPayload::notice);

	@Override
	public Type<LiftPayload> type() {
		return TYPE;
	}
}
