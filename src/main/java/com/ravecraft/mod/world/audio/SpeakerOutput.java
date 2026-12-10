package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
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
 */
public record SpeakerOutput(Vec3 position, Optional<BlockPos> block, SpeakerKind kind,
		OutputChannel channel, double gainDb, double drive) {
	/** Keeps an immutable copy of the block position. */
	public SpeakerOutput {
		block = block.map(BlockPos::immutable);
	}

	/**
	 * A speaker that is not overloaded.
	 *
	 * @param position where its sound comes from
	 * @param block its block, when it is placed
	 * @param kind its kind
	 * @param channel the channel it plays
	 * @param gainDb the gain of the amplifiers feeding it, in decibels
	 */
	public SpeakerOutput(Vec3 position, Optional<BlockPos> block, SpeakerKind kind, OutputChannel channel, double gainDb) {
		this(position, block, kind, channel, gainDb, 0);
	}
}
