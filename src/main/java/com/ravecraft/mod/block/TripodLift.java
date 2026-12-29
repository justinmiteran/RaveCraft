package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.Tripod;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.CableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Raises and lowers a tripod, with the top on its plate and its cables. */
public final class TripodLift {
	private TripodLift() {
	}

	/**
	 * Raises a tripod by one block, when it can be.
	 *
	 * @param level the level
	 * @param base the base of the tripod
	 * @return {@link Tripod.Move#OK}, or why nothing changed
	 */
	public static Tripod.Move raise(ServerLevel level, BlockPos base) {
		int height = level.getBlockState(base).getValue(TripodBlock.HEIGHT);
		BlockPos cell = base.above(height);
		Tripod.Load load = load(level, cell);
		BlockPos reached = load == Tripod.Load.NONE ? cell : cell.above();
		Tripod.Move move = Tripod.raise(height, load, free(level, reached, plate(level, cell)),
				reaches(level, load, cell, cell.above()));
		if (move == Tripod.Move.OK) {
			apply(level, base, height, height + 1);
		}
		return move;
	}

	/**
	 * Lowers a tripod by one block, when it can be.
	 *
	 * @param level the level
	 * @param base the base of the tripod
	 * @return {@link Tripod.Move#OK}, or why nothing changed
	 */
	public static Tripod.Move lower(ServerLevel level, BlockPos base) {
		int height = level.getBlockState(base).getValue(TripodBlock.HEIGHT);
		BlockPos cell = base.above(height);
		Tripod.Load load = load(level, cell);
		Tripod.Move move = Tripod.lower(height, load, reaches(level, load, cell, cell.below()));
		if (move == Tripod.Move.OK) {
			apply(level, base, height, height - 1);
		}
		return move;
	}

	private static Tripod.Load load(ServerLevel level, BlockPos cell) {
		if (!isSpeaker(level, cell)) {
			return Tripod.Load.NONE;
		}
		return isSpeaker(level, cell.above()) ? Tripod.Load.OTHER : Tripod.Load.ONE_TOP;
	}

	private static boolean isSpeaker(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		// A hanging speaker is held from above: the tripod neither carries it nor counts it.
		return state.getBlock() instanceof LinkedSpeakerBlock && !ColumnPlacement.isHanging(state);
	}

	/** What would fill the cell the tripod reaches: the top, or the plate itself. */
	private static BlockState plate(ServerLevel level, BlockPos cell) {
		return isSpeaker(level, cell) ? level.getBlockState(cell) : ModBlocks.SPEAKER_TRIPOD.defaultBlockState();
	}

	private static boolean free(ServerLevel level, BlockPos pos, BlockState filling) {
		return level.isInsideBuildHeight(pos) && level.getBlockState(pos).canBeReplaced()
				&& level.isUnobstructed(filling, pos, CollisionContext.empty());
	}

	private static boolean reaches(ServerLevel level, Tripod.Load load, BlockPos from, BlockPos to) {
		return load != Tripod.Load.ONE_TOP || CableNetwork.get(level).devices().canMove(from, to);
	}

	/** Moves the top first, then rewrites the parts, and only then lets the neighbours look. */
	private static void apply(ServerLevel level, BlockPos base, int from, int to) {
		BlockPos cell = base.above(from);
		boolean loaded = isSpeaker(level, cell);
		if (loaded) {
			SpeakerCarry.carry(level, cell, base.above(to));
		}
		for (int part = 0; part < to; part++) {
			SpeakerCarry.set(level, base.above(part), ModBlocks.SPEAKER_TRIPOD.defaultBlockState()
					.setValue(TripodBlock.HEIGHT, to).setValue(TripodBlock.PART, part));
		}
		if (to < from) {
			SpeakerCarry.empty(level, loaded ? cell : base.above(to));
		}
		for (int part = 0; part <= Math.max(from, to); part++) {
			SpeakerCarry.settle(level, base.above(part));
		}
		LiftGlide.show(level, base, LiftGlide.tripod(level, base, from, to, loaded));
	}
}
