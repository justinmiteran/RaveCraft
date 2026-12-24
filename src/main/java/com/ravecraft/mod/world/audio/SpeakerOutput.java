package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * One speaker a session sounds from: a speaker itself, or a speaker linked to a media player.
 *
 * @param position where its sound comes from
 * @param block its block, when it is placed
 * @param kind its kind, which picks its acoustic profile
 * @param channel the channel of the stream it plays
 * @param gainDb the gain of the amplifiers feeding it, in decibels; 0 without amplifier
 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier, above 1 it clips
 * @param paths the ways the signal reaches it through mixer tables; empty when no table is crossed
 * @param band what the system processors on its way let through
 * @param facing where its front looks; always north for a speaker that plays by itself, which joins no group
 */
public record SpeakerOutput(Vec3 position, Optional<BlockPos> block, SpeakerKind kind,
		OutputChannel channel, double gainDb, double drive, List<RoutedPath> paths,
		ProcessorBand band, Facing4 facing) {
	/** Keeps an immutable copy of the block position and of the paths. */
	public SpeakerOutput {
		block = block.map(BlockPos::immutable);
		paths = List.copyOf(paths);
	}
}
