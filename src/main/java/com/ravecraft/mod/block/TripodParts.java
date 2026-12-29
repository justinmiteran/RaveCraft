package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.Tripod;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The parts of a tripod, stacked one per block: which block is which part, and what moves or breaks them all. */
final class TripodParts {
	private TripodParts() {
	}

	/** Whether {@code other} is part {@code part} of the same tripod as {@code state}. */
	static boolean isPart(Block tripod, BlockState other, BlockState state, int part) {
		return other.is(tripod) && other.getValue(TripodBlock.PART) == part
				&& other.getValue(TripodBlock.HEIGHT).equals(state.getValue(TripodBlock.HEIGHT));
	}

	/** Whether the part {@code state} holds: the base on a sturdy floor, any other part on the part below it. */
	static boolean stands(Block tripod, BlockState state, LevelReader level, BlockPos pos) {
		int part = state.getValue(TripodBlock.PART);
		return part == 0 ? Block.canSupportCenter(level, pos.below(), Direction.UP)
				: isPart(tripod, level.getBlockState(pos.below()), state, part - 1);
	}

	/** Whether the part {@code state} is still whole after its neighbour on {@code side} changed. */
	static boolean whole(Block tripod, BlockState state, LevelReader level, BlockPos pos, Direction side,
			BlockState neighbour) {
		return switch (side) {
			case DOWN -> state.canSurvive(level, pos);
			case UP -> TripodBlock.isPlate(state) || isPart(tripod, neighbour, state, state.getValue(TripodBlock.PART) + 1);
			default -> true;
		};
	}

	/** Only the base drops the tripod: a player who breaks another part in creative removes the base first. */
	static void breakBase(Block tripod, Level level, BlockPos pos, BlockState state, Player player) {
		BlockPos base = pos.below(state.getValue(TripodBlock.PART));
		BlockState bottom = level.getBlockState(base);
		if (!level.isClientSide() && player.preventsBlockDrops() && !base.equals(pos) && bottom.is(tripod)) {
			level.setBlock(base, bottom.getFluidState().createLegacyBlock(),
					Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
	}

	/** An empty hand raises the tripod; sneaking, it lowers it, and a refusal is shown above the hotbar. */
	static InteractionResult lift(Block tripod, BlockState state, Level level, BlockPos pos, Player player) {
		BlockPos base = pos.below(state.getValue(TripodBlock.PART));
		if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !level.getBlockState(base).is(tripod)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server && !LiftGlide.waits(server, base, tripod)) {
			Tripod.Move move = player.isSecondaryUseActive() ? TripodLift.lower(server, base)
					: TripodLift.raise(server, base);
			if (move == Tripod.Move.OK) {
				LiftGlide.rest(server, base, tripod);
			} else {
				player.sendOverlayMessage(Component.translatable("message.ravecraft.tripod." + key(move)));
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static String key(Tripod.Move move) {
		return move == Tripod.Move.CABLE_TOO_SHORT ? "cable" : move.name().toLowerCase(Locale.ROOT);
	}
}
