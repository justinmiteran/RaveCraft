package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.Clip;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Where a player started laying a cable, and the clips laid since.
 *
 * @param pos the device the cable starts at
 * @param socket its socket
 * @param color the colour of the cable
 * @param clips the clips laid so far
 */
public record PendingStart(BlockPos pos, int socket, int color, List<Clip> clips) {
	/**
	 * Keeps immutable copies.
	 *
	 * @param pos the device the cable starts at
	 * @param socket its socket
	 * @param color the colour of the cable
	 * @param clips the clips laid so far
	 */
	public PendingStart {
		pos = pos.immutable();
		clips = List.copyOf(clips);
	}
}
