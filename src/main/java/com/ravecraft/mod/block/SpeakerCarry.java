package com.ravecraft.mod.block;

import com.ravecraft.mod.RaveCraft;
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

/**
 * Moves placed speakers with all they hold. Nothing drops and no neighbour looks until {@link #settle}, so that blocks
 * that hold each other can move one after the other.
 */
final class SpeakerCarry {
	/** Clients see the change; neighbours and drops wait. */
	static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private SpeakerCarry() {
	}

	/**
	 * Moves a speaker with its cables, which the caller has checked, and its data. Its old cell still holds a copy of
	 * the block: the caller fills or empties it, before anything else enters it.
	 */
	static void carry(ServerLevel level, BlockPos from, BlockPos to) {
		CableNetwork.get(level).devices().shift(from, to);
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
	static void set(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED,
				level.getFluidState(pos).is(Fluids.WATER)), FLAGS);
	}

	/** Empties a cell, but for its water. */
	static void empty(ServerLevel level, BlockPos pos) {
		level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), FLAGS);
	}

	/** Lets the neighbours of a cell look at what it became. */
	static void settle(ServerLevel level, BlockPos pos) {
		level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
		level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
	}
}
