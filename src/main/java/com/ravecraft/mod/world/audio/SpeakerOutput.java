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
 */
public record SpeakerOutput(Vec3 position, Optional<BlockPos> block, SpeakerKind kind,
		OutputChannel channel) {
	/** Keeps an immutable copy of the block position. */
	public SpeakerOutput {
		block = block.map(BlockPos::immutable);
	}
}
