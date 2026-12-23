package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.StackRules;
import com.ravecraft.mod.world.speaker.LineColumns;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where a line array module may go: under a bumper or a module, or else on a festival sub or a module, in a column of
 * at most {@link ColumnRules#MAX_MODULES}, facing the way of the block that holds it.
 */
public final class ModulePlacement {
	private ModulePlacement() {
	}

	/**
	 * Why a module may not go at {@code pos}.
	 *
	 * @param level the level
	 * @param pos where the module would go
	 * @return the key of the message saying why, empty when it may go there
	 */
	public static Optional<String> refusal(LevelReader level, BlockPos pos) {
		if (facing(level, pos).isEmpty()) {
			return Optional.of("message.ravecraft.module_place");
		}
		int modules = LineColumns.count(level, pos.above(), Direction.UP)
				+ LineColumns.count(level, pos.below(), Direction.DOWN);
		return ColumnRules.fits(modules) ? Optional.empty() : Optional.of("message.ravecraft.column_full");
	}

	/**
	 * The facing of what a module at {@code pos} would hang from, or else stand on.
	 *
	 * @param level the level
	 * @param pos where the module would go
	 * @return the holder's facing, empty when nothing there holds a module
	 */
	static Optional<Direction> facing(LevelReader level, BlockPos pos) {
		BlockState above = level.getBlockState(pos.above());
		if (ColumnRules.mayHang(hang(above))) {
			return Optional.of(above.getValue(BumperBlock.FACING));
		}
		if (StackRules.accepts(SpeakerKind.LINE_ARRAY, SpeakerSupport.at(level, pos.below()))) {
			return Optional.of(level.getBlockState(pos.below()).getValue(BumperBlock.FACING));
		}
		return Optional.empty();
	}

	private static ColumnRules.Hang hang(BlockState above) {
		if (above.getBlock() instanceof BumperBlock) {
			return ColumnRules.Hang.BUMPER;
		}
		return above.getBlock() instanceof LineModuleBlock ? ColumnRules.Hang.MODULE : ColumnRules.Hang.NONE;
	}
}
