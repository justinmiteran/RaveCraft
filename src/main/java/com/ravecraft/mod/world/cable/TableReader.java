package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerTables;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

/** Reads the mixer tables from the blocks of a level, on the server as on the client. Stateless. */
public final class TableReader {
	private static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	private TableReader() {
	}

	/** The tables of a row, which keep the blocks they had; {@code fresh}, when not null, is the block that joins them. */
	static List<MixerTables.Table> row(BlockGetter level, BlockPos pos, BlockState state, @Nullable BlockPos fresh) {
		Facing4 facing = CableDevice.facing(state.getValue(FACING));
		Predicate<DevicePos> fuses = at -> fuses(state, level.getBlockState(CableDevice.blockPos(at)));
		return fresh == null ? MixerTables.rowOf(CableDevice.pos(pos), facing, fuses, at -> isMaster(level, at))
				: MixerTables.rowWith(CableDevice.pos(fresh), facing, fuses, at -> isMaster(level, at));
	}

	private static boolean isMaster(BlockGetter level, DevicePos at) {
		return level.getBlockState(CableDevice.blockPos(at)).getValueOrElse(TableBlock.MASTER, false);
	}

	/**
	 * The blocks of the table the mixer block at {@code pos} belongs to, left to right seen from the front.
	 *
	 * @param level the level
	 * @param pos a block
	 * @return its table's blocks; none when the block is no mixer
	 */
	public static List<BlockPos> tableBlocks(BlockGetter level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof TableBlock)) {
			return List.of();
		}
		return MixerTables.tableOf(CableDevice.pos(pos), CableDevice.facing(state.getValue(FACING)),
				at -> fuses(state, level.getBlockState(CableDevice.blockPos(at))), at -> isMaster(level, at))
				.blocks().stream().map(CableDevice::blockPos).toList();
	}

	/**
	 * Whether two mixer blocks side by side join one table: the same model, facing the same way.
	 *
	 * @param state a mixer block
	 * @param other the block beside it
	 * @return whether they join
	 */
	public static boolean fuses(BlockState state, BlockState other) {
		return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING);
	}
}
