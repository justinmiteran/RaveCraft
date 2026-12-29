package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.StackRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/** What is around a line array speaker to place, read for {@link ColumnRules}. */
public final class ColumnPlacement {
	private static final int NOTHING = -1;
	private static final int BUMPER = 0;

	private ColumnPlacement() {
	}

	/**
	 * Why a line array speaker may not go at {@code pos}.
	 *
	 * @param level the level
	 * @param pos where the speaker would go
	 * @return the key of the message saying why, empty when it may go there
	 */
	public static Optional<String> refusal(LevelReader level, BlockPos pos) {
		return switch (spot(level, pos)) {
			case ColumnRules.At _ -> Optional.empty();
			case ColumnRules.Refusal.NO_SUPPORT -> Optional.of("message.ravecraft.column_place");
			case ColumnRules.Refusal.FULL -> Optional.of("message.ravecraft.column_full");
		};
	}

	/** Where a line array speaker placed at {@code pos} goes in its column. */
	static ColumnRules.Spot spot(LevelReader level, BlockPos pos) {
		return ColumnRules.spot(held(level.getBlockState(pos.above())), stacked(level, pos));
	}

	/** What {@code above} holds a speaker with, as {@link ColumnRules#spot} counts it. */
	static int held(BlockState above) {
		if (above.getBlock() instanceof BumperBlock) {
			return BUMPER;
		}
		return isHanging(above) ? above.getValue(LineArrayBlock.PLACE) : NOTHING;
	}

	/** Whether {@code state} is a line array speaker that hangs. */
	static boolean isHanging(BlockState state) {
		return state.getValueOrElse(LineArrayBlock.PLACE, ColumnRules.GROUND) != ColumnRules.GROUND;
	}

	/** The speakers standing on a sub under {@code pos}; reads at most {@link ColumnRules#MAX_BLOCKS} blocks down. */
	private static int stacked(LevelReader level, BlockPos pos) {
		if (!StackRules.accepts(SpeakerKind.LINE_ARRAY, SpeakerSupport.at(level, pos.below()))) {
			return NOTHING;
		}
		int speakers = 0;
		while (speakers < ColumnRules.MAX_BLOCKS
				&& level.getBlockState(pos.below(speakers + 1)).getBlock() instanceof LineArrayBlock) {
			speakers++;
		}
		return speakers;
	}
}
