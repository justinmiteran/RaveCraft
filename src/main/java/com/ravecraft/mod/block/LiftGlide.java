package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.Glide;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.world.LiftNotice;
import com.ravecraft.mod.world.LiftNotice.Piece;
import com.ravecraft.mod.world.LiftNotice.Role;
import com.ravecraft.mod.world.LiftNotices;
import com.ravecraft.mod.world.ServerParts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What players see of a tripod or a chain hoist that moves: its blocks glide to the cells they already are in. */
public final class LiftGlide {
	private LiftGlide() {
	}

	/**
	 * What to draw after a hoist moved its column.
	 *
	 * @param level the level, with the column at its new place
	 * @param hoist the motor
	 * @param chain how many blocks of chain are out now
	 * @param column the cells the bumper and its speakers are in now
	 * @param down whether they went down
	 * @return the movement
	 */
	public static LiftNotice hoist(ServerLevel level, BlockPos hoist, int chain, List<BlockPos> column, boolean down) {
		List<Piece> pieces = new ArrayList<>();
		if (!down) {
			// The block of chain that went into the motor.
			pieces.add(new Piece(hoist, LineArrayBlocks.HOIST_CHAIN.defaultBlockState(), Role.VANISHES));
		}
		for (int i = 1; i <= chain; i++) {
			pieces.add(moves(level, hoist.below(i)));
		}
		column.forEach(pos -> pieces.add(moves(level, pos)));
		return new LiftNotice(down, pieces);
	}

	/**
	 * What to draw after a tripod moved. The taller of its two shapes is drawn all along: its plate slides out of the
	 * part below it, or into it.
	 *
	 * @param level the level, with the tripod at its new height
	 * @param base the base of the tripod
	 * @param from its height before
	 * @param to its height now
	 * @param loaded whether it carries a top
	 * @return the movement
	 */
	public static LiftNotice tripod(ServerLevel level, BlockPos base, int from, int to, boolean loaded) {
		boolean down = to < from;
		BlockPos plate = base.above(to - 1);
		List<Piece> pieces = new ArrayList<>();
		if (down) {
			pieces.add(new Piece(plate, part(from, to - 1), Role.STAYS));
			pieces.add(new Piece(plate, part(from, from - 1), Role.VANISHES));
		} else {
			pieces.add(moves(level, plate));
		}
		if (loaded) {
			pieces.add(moves(level, base.above(to)));
		}
		return new LiftNotice(down, pieces);
	}

	/**
	 * Shows a movement to the players who see it.
	 *
	 * @param level the level
	 * @param pos one of the blocks that moved
	 * @param notice what moved
	 */
	static void show(ServerLevel level, BlockPos pos, LiftNotice notice) {
		LiftNotices notices = ServerParts.of(level.getServer()).lifts();
		PlayerLookup.tracking(level, pos).forEach(player -> notices.lifted(player, notice));
	}

	/** Whether the lift at {@code pos} still waits after its last step: a click held down moves it at a steady pace. */
	static boolean waits(ServerLevel level, BlockPos pos, Block lift) {
		return level.getBlockTicks().hasScheduledTick(pos, lift);
	}

	/** Makes the lift at {@code pos} wait before its next step. The tick itself does nothing. */
	static void rest(ServerLevel level, BlockPos pos, Block lift) {
		level.scheduleTick(pos, lift, Glide.PACE_TICKS);
	}

	private static Piece moves(ServerLevel level, BlockPos pos) {
		return new Piece(pos, level.getBlockState(pos), Role.MOVES);
	}

	private static BlockState part(int height, int part) {
		return ModBlocks.SPEAKER_TRIPOD.defaultBlockState().setValue(TripodBlock.HEIGHT, height)
				.setValue(TripodBlock.PART, part);
	}
}
