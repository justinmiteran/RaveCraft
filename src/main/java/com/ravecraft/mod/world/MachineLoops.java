package com.ravecraft.mod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Plays a working machine's loop, on a client; called every client tick, so it keeps at most one loop per machine. */
@FunctionalInterface
public interface MachineLoops {
	/**
	 * A machine works this tick.
	 *
	 * @param level the client level
	 * @param pos the machine's position
	 * @param machine the machine's block
	 * @param loop the sound of its work
	 */
	void working(Level level, BlockPos pos, Block machine, SoundEvent loop);
}
