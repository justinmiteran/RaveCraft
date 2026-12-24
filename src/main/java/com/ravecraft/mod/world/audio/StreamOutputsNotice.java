package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The speakers a playing media player sounds from.
 *
 * @param speakerId the media player
 * @param dimension the dimension it is in
 * @param outputs its speakers
 */
public record StreamOutputsNotice(UUID speakerId, ResourceKey<Level> dimension, List<Output> outputs) {
	/**
	 * One speaker of a media player.
	 *
	 * @param pos where it stands
	 * @param kind what it is
	 * @param channel the channel it plays
	 * @param gainDb the gain of the amplifiers feeding it, in decibels
	 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier, above 1 it clips
	 * @param paths the ways the signal reaches it through mixer tables; empty when no table is crossed
	 * @param band what the system processors on its way let through
	 * @param facing where its front looks
	 */
	public record Output(BlockPos pos, SpeakerKind kind, OutputChannel channel, double gainDb, double drive,
			List<RoutedPath> paths, ProcessorBand band, Facing4 facing) {
		/**
		 * Keeps an immutable copy of the position.
		 *
		 * @param pos where it stands
		 * @param kind what it is
		 * @param channel the channel it plays
		 * @param gainDb the gain of the amplifiers feeding it
		 * @param drive its overload
		 * @param paths its paths through mixer tables
		 * @param band the band of its processors
		 * @param facing where its front looks
		 */
		public Output {
			pos = pos.immutable();
			paths = List.copyOf(paths);
		}
	}

	/**
	 * Copies the outputs.
	 *
	 * @param speakerId the media player
	 * @param dimension the dimension it is in
	 * @param outputs its speakers
	 */
	public StreamOutputsNotice {
		outputs = List.copyOf(outputs);
	}
}
