package com.ravecraft.mod.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Blocks that a tripod or a chain hoist just moved by one, to be drawn gliding to their new cells.
 *
 * @param down whether they went down
 * @param pieces what to draw
 */
public record LiftNotice(boolean down, List<Piece> pieces) {
	/**
	 * One block drawn during the movement.
	 *
	 * @param pos the cell it ends in
	 * @param state the block drawn
	 * @param role how it takes part in the movement
	 */
	public record Piece(BlockPos pos, BlockState state, Role role) {
		/**
		 * Keeps an immutable copy of the position.
		 *
		 * @param pos the cell it ends in
		 * @param state the block drawn
		 * @param role how it takes part in the movement
		 */
		public Piece {
			pos = pos.immutable();
		}
	}

	/** How a piece takes part in the movement. */
	public enum Role {
		/** The block of its cell, which glides there. */
		MOVES,
		/** Drawn in place of the block of its cell, without moving. */
		STAYS,
		/** Glides into a cell that holds something else, where it disappears. */
		VANISHES
	}

	/**
	 * Copies the pieces.
	 *
	 * @param down whether they went down
	 * @param pieces what to draw
	 */
	public LiftNotice {
		pieces = List.copyOf(pieces);
	}
}
