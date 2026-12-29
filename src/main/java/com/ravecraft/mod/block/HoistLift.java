package com.ravecraft.mod.block;

import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.ClipCover;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.HoistRules;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.PendingCables;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Raises and lowers the columns of chain hoists, with their speakers and their cables. */
public final class HoistLift {
	private HoistLift() {
	}

	/**
	 * What hangs from a motor.
	 *
	 * @param hoist the motor
	 * @param chain how many blocks of chain are out
	 * @param blocks the bumper, then its speakers from the top down; empty when no bumper hangs
	 */
	private record Column(BlockPos hoist, int chain, List<BlockPos> blocks) {
		private List<BlockPos> speakers() {
			return blocks.subList(Math.min(1, blocks.size()), blocks.size());
		}
	}

	/**
	 * Moves the columns of several hoists by one block: all of them, or none.
	 *
	 * @param level the level
	 * @param hoists the motors
	 * @param down true to lower them, false to raise them
	 * @return {@link HoistRules.Move#OK}, or the first reason why nothing changed
	 */
	public static HoistRules.Move step(ServerLevel level, List<BlockPos> hoists, boolean down) {
		List<Column> columns = hoists.stream().distinct().map(hoist -> column(level, hoist)).toList();
		for (Column column : columns) {
			HoistRules.Move move = HoistRules.step(state(level, column, down), down);
			if (move != HoistRules.Move.OK) {
				return move;
			}
		}
		List<BlockPos> speakers = columns.stream().flatMap(column -> column.speakers().stream()).toList();
		if (!CableNetwork.get(level).devices().canShift(speakers, side(down).getStepY())) {
			return HoistRules.Move.CABLE_TOO_SHORT;
		}
		columns.forEach(column -> move(level, column, down));
		columns.forEach(column -> settle(level, column, down));
		columns.forEach(column -> show(level, column, down));
		return HoistRules.Move.OK;
	}

	/**
	 * Shows a player, above the hotbar, why a step was refused.
	 *
	 * @param player the player
	 * @param move the refusal
	 */
	public static void tell(Player player, HoistRules.Move move) {
		player.sendOverlayMessage(Component.translatable("message.ravecraft.hoist." + move.name().toLowerCase(Locale.ROOT)));
	}

	private static Direction side(boolean down) {
		return down ? Direction.DOWN : Direction.UP;
	}

	/** Reads what hangs from the motor at {@code hoist}, nothing when there is no motor. */
	private static Column column(ServerLevel level, BlockPos hoist) {
		if (!level.getBlockState(hoist).is(LineArrayBlocks.HOIST)) {
			return new Column(hoist, 0, List.of());
		}
		int chain = 0;
		while (chain < HoistRules.MAX_CHAIN && level.getBlockState(hoist.below(chain + 1)).is(LineArrayBlocks.HOIST_CHAIN)) {
			chain++;
		}
		// The bumper counts as place 0 of its column.
		List<BlockPos> blocks = new ArrayList<>();
		BlockPos next = hoist.below(chain + 1);
		while (blocks.size() <= ColumnRules.MAX_BLOCKS && ColumnPlacement.held(level.getBlockState(next)) == blocks.size()) {
			blocks.add(next);
			next = next.below();
		}
		return new Column(hoist, chain, List.copyOf(blocks));
	}

	private static HoistRules.Column state(ServerLevel level, Column column, boolean down) {
		if (column.blocks().isEmpty()) {
			return new HoistRules.Column(column.chain(), false, false, false);
		}
		CableGraph graph = CableNetwork.get(level).graph();
		// Going up, the chain above the bumper goes away.
		Stream<BlockPos> changing = Stream.concat(column.blocks().stream(),
				down ? Stream.empty() : Stream.of(column.blocks().getFirst().above()));
		boolean clipped = changing.map(CableDevice::pos).anyMatch(graph.clips().hosts()::contains);
		return new HoistRules.Column(column.chain(), true, free(level, graph, column, down), clipped);
	}

	/**
	 * Whether the column may enter the cells one block further. All but the leading one are its own: two columns never
	 * meet, since the motor of the lower one stands between them. Going up, the first speaker takes the cell of the
	 * bumper, thin enough to leave room for a clip on the wall beside it.
	 */
	private static boolean free(ServerLevel level, CableGraph graph, Column column, boolean down) {
		List<BlockPos> blocks = column.blocks();
		BlockPos entered = (down ? blocks.getLast() : blocks.getFirst()).relative(side(down));
		Stream<BlockPos> filled = down || blocks.size() == 1 ? Stream.of(entered) : Stream.of(entered, blocks.getFirst());
		BlockState there = level.getBlockState(entered);
		boolean open = there.canBeReplaced() || !down && there.is(LineArrayBlocks.HOIST_CHAIN);
		return open && level.isInsideBuildHeight(entered) && filled.map(CableDevice::pos).noneMatch(cell -> ClipCover.covered(graph, cell))
				&& blocks.stream().allMatch(pos -> level.isUnobstructed(level.getBlockState(pos), pos.relative(side(down)),
						CollisionContext.empty()));
	}

	/** Moves the blocks one by one from the leading end, each old cell emptied before the next block enters it. */
	private static void move(ServerLevel level, Column column, boolean down) {
		BlockPos bumper = column.blocks().getFirst();
		for (BlockPos from : down ? column.blocks().reversed() : column.blocks()) {
			BlockPos to = from.relative(side(down));
			if (from.equals(bumper)) {
				// Going up, it takes the place of the last block of chain.
				level.setBlock(to, level.getBlockState(from), SpeakerCarry.FLAGS);
			} else {
				SpeakerCarry.carry(level, from, to);
				PendingCables.of(level.getServer()).moved(level, from, to);
			}
			SpeakerCarry.empty(level, from);
		}
		if (down) {
			level.setBlock(bumper, LineArrayBlocks.HOIST_CHAIN.defaultBlockState(), SpeakerCarry.FLAGS);
		}
	}

	/** Lets the neighbours look at every cell that changed. */
	private static void settle(ServerLevel level, Column column, boolean down) {
		column.blocks().forEach(pos -> SpeakerCarry.settle(level, pos));
		SpeakerCarry.settle(level, (down ? column.blocks().getLast() : column.blocks().getFirst()).relative(side(down)));
	}

	/** Shows the players nearby the column gliding to the place it now has. */
	private static void show(ServerLevel level, Column column, boolean down) {
		List<BlockPos> moved = column.blocks().stream().map(pos -> pos.relative(side(down))).toList();
		LiftGlide.show(level, column.hoist(), LiftGlide.hoist(level, column.hoist(), column.chain() + (down ? 1 : -1), moved,
				down));
	}
}
