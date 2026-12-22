package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.MachineBlockEntity;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.MachineLoops;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The machines' client ticker: hands the machines that work to the client's sound engine ({@link MachineLoops}),
 * which common code reaches through its level. Nothing plays on a dedicated server.
 */
public final class MachineSounds {
	private MachineSounds() {
	}

	/**
	 * The machines' client ticker: hands the machine to the client's loops while it is lit.
	 *
	 * @param level the client level
	 * @param pos the machine's position
	 * @param state the machine's state
	 * @param entity the machine's block entity, unused
	 */
	public static void clientTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity entity) {
		if (state.getValue(MachineBlock.LIT) && state.getBlock() instanceof MachineBlock machine) {
			ClientSide.of(level).machineLoops().working(level, pos, machine, machine.effects().sound());
		}
	}
}
