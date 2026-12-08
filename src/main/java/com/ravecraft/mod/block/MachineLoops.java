package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Plays a working machine's loop, on a client; called every client tick, so it keeps at most one loop per machine. */
@FunctionalInterface
public interface MachineLoops {
	/**
	 * A machine works this tick.
	 *
	 * @param level the client level
	 * @param pos the machine's position
	 * @param machine the machine's block
	 */
	void working(Level level, BlockPos pos, MachineBlock machine);
}
