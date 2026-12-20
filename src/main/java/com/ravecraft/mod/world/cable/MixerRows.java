package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.cable.MixerTables;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the Master of each mixer table in the world up to date, and unplugs the sockets a block loses. Stateless. */
public final class MixerRows {
	private MixerRows() {
	}

	/**
	 * Adds a mixer block just placed to the cable graph, which keeps it even without cables, then refreshes its row.
	 *
	 * @param level the level
	 * @param pos the block
	 * @param model its model
	 */
	public static void placed(ServerLevel level, BlockPos pos, MixerModel model) {
		BlockState state = level.getBlockState(pos);
		CableNetwork.get(level).devices().placed(pos, Device.mixer(model, CableDevice.facing(state.getValue(MixerBlock.FACING))));
		refresh(level, pos);
	}

	/**
	 * Recomputes the tables of the row a mixer block stands in and gives each its Master. The Master outputs' cables
	 * follow the role to its new block when they still reach; otherwise they hang or fall, as do the cables of the right
	 * voie of a block that gains the role.
	 *
	 * @param level the level
	 * @param pos a block of the row
	 */
	public static void refresh(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof MixerBlock)) {
			return;
		}
		for (MixerTables.Table table : MixerTables.rowOf(CableDevice.pos(pos),
				CableDevice.facing(state.getValue(MixerBlock.FACING)),
				at -> fuses(state, level.getBlockState(CableDevice.blockPos(at))))) {
			handMasterCables(level, table);
			for (DevicePos block : table.blocks()) {
				setMaster(level, CableDevice.blockPos(block), block.equals(table.master()));
			}
		}
	}

	/** Moves the Master outputs' cables of a block that is losing the role to the table's new Master. */
	private static void handMasterCables(ServerLevel level, MixerTables.Table table) {
		BlockPos master = CableDevice.blockPos(table.master());
		MixerModel model = ((MixerBlock) level.getBlockState(master).getBlock()).model();
		CableDevices devices = CableNetwork.get(level).devices();
		for (DevicePos block : table.blocks()) {
			BlockPos at = CableDevice.blockPos(block);
			if (!at.equals(master) && level.getBlockState(at).getValue(MixerBlock.MASTER)) {
				IntStream.range(model.masterLeft(), model.sockets()).forEach(socket -> devices.moveSocket(at, master, socket));
			}
		}
	}

	private static boolean fuses(BlockState state, BlockState other) {
		return other.is(state.getBlock()) && other.getValue(MixerBlock.FACING) == state.getValue(MixerBlock.FACING);
	}

	/** Gives or takes the Master role, and unplugs the sockets the block no longer has. */
	private static void setMaster(ServerLevel level, BlockPos pos, boolean master) {
		BlockState state = level.getBlockState(pos);
		if (state.getValue(MixerBlock.MASTER) == master) {
			return;
		}
		level.setBlock(pos, state.setValue(MixerBlock.MASTER, master), Block.UPDATE_CLIENTS);
		MixerModel model = ((MixerBlock) state.getBlock()).model();
		CableDevices devices = CableNetwork.get(level).devices();
		for (int socket = 0; socket < model.sockets(); socket++) {
			if (model.active(socket, !master) && !model.active(socket, master)) {
				devices.release(pos, socket);
			}
		}
	}
}
