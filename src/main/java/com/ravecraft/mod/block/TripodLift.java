package com.ravecraft.mod.block;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.Tripod;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Raises and lowers a tripod, with the top on its plate and its cables. */
public final class TripodLift {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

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
			carry(level, cell, base.above(to));
		}
		for (int part = 0; part < to; part++) {
			set(level, base.above(part), ModBlocks.SPEAKER_TRIPOD.defaultBlockState()
					.setValue(TripodBlock.HEIGHT, to).setValue(TripodBlock.PART, part));
		}
		if (to < from) {
			BlockPos left = loaded ? cell : base.above(to);
			level.setBlock(left, level.getFluidState(left).createLegacyBlock(), FLAGS);
		}
		for (int part = 0; part <= Math.max(from, to); part++) {
			BlockPos pos = base.above(part);
			level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
			level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
		}
	}

	private static void carry(ServerLevel level, BlockPos from, BlockPos to) {
		CableNetwork.get(level).devices().move(from, to);
		CompoundTag data = speaker(level, from).saveWithoutMetadata(level.registryAccess());
		set(level, to, level.getBlockState(from));
		BlockEntity moved = speaker(level, to);
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(moved.problemPath(),
				RaveCraft.LOGGER)) {
			moved.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), data));
		}
		moved.setChanged();
	}

	private static BlockEntity speaker(ServerLevel level, BlockPos pos) {
		return Objects.requireNonNull(level.getBlockEntity(pos), "speaker");
	}

	/** Writes a block that keeps the water of its cell. */
	private static void set(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED,
				level.getFluidState(pos).is(Fluids.WATER)), FLAGS);
	}
}
