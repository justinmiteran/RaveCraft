package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.signal.MixPath;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * A loaded speaker of a media player, with the output socket its chain hangs on.
 *
 * @param pos the speaker
 * @param socket the output socket of the media player, 0 or 1
 * @param gainDb the gain of the amplifiers feeding it, in decibels
 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier
 * @param paths the ways the signal reaches it through mixer tables; empty when no table is crossed
 * @param band what the system processors on its way let through
 */
public record SocketSpeaker(BlockPos pos, int socket, double gainDb, double drive, List<MixPath> paths,
		ProcessorBand band) {
	/** Copies the paths. */
	public SocketSpeaker {
		paths = List.copyOf(paths);
	}
}
