package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.Scenes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The Master role of a mixer block: given, taken, or left to the next block when its own is broken. */
public final class MasterRole {
	private MasterRole() {
	}

	/**
	 * Hands the role and the Master settings of a mixer block that is being broken to the next block of its table, on its
	 * left. The scenes stay with the broken block's item.
	 *
	 * @param device the block's entity
	 */
	public static void leaving(BlockEntity device) {
		BlockState state = device.getBlockState();
		if (!(device.getLevel() instanceof ServerLevel level) || !(device instanceof PlacedMixer mixer)
				|| !state.getValue(TableBlock.MASTER)) {
			return;
		}
		Facing4 facing = CableDevice.facing(state.getValue(HorizontalDirectionalBlock.FACING));
		BlockPos next = device.getBlockPos().offset(-facing.rightX(), 0, -facing.rightZ());
		BlockState beside = level.getBlockState(next);
		if (TableReader.fuses(state, beside) && !beside.getValue(TableBlock.MASTER)
				&& level.getBlockEntity(next) instanceof PlacedMixer heir) {
			set(level, next, true);
			heir.takeMaster(mixer.settings().master(), Scenes.EMPTY);
		}
	}

	/** Gives or takes the Master role, and unplugs the sockets the block no longer has; true when the role changed. */
	static boolean set(ServerLevel level, BlockPos pos, boolean master) {
		BlockState state = level.getBlockState(pos);
		if (state.getValue(TableBlock.MASTER) == master) {
			return false;
		}
		level.setBlock(pos, state.setValue(TableBlock.MASTER, master), Block.UPDATE_CLIENTS);
		MixerModel model = ((TableBlock) state.getBlock()).model();
		CableDevices devices = CableNetwork.get(level).devices();
		for (int socket = 0; socket < model.plan().size(); socket++) {
			if (model.active(socket, !master) && !model.active(socket, master)) {
				devices.release(pos, socket);
			}
		}
		return true;
	}
}
