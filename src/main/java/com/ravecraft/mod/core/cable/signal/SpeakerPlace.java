package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;

/**
 * Where a speaker is and what it is.
 *
 * @param pos its block, the main one when it has two
 * @param kind its model
 * @param channel the channel it plays
 * @param gainDb the gain of the amplifiers feeding it, in decibels; 0 without amplifier
 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier, above 1 it clips
 * @param paths the ways the signal reaches it through mixer tables; empty when no table is crossed
 * @param band what the system processors on its way let through
 * @param facing where its front looks
 */
public record SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb, double drive,
		List<RoutedPath> paths, ProcessorBand band, Facing4 facing) {
	/**
	 * Copies the paths.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 * @param gainDb the gain of the amplifiers feeding it
	 * @param drive its overload
	 * @param paths its paths through mixer tables
	 * @param band the band of its processors
	 * @param facing where its front looks
	 */
	public SpeakerPlace {
		paths = List.copyOf(paths);
	}

	/**
	 * A speaker facing north, fed by no mixer table or processor.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 * @param gainDb the gain of the amplifiers feeding it
	 * @param drive its overload
	 */
	public SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb, double drive) {
		this(pos, kind, channel, gainDb, drive, List.of(), ProcessorBand.NONE, Facing4.NORTH);
	}

	/**
	 * A speaker facing north, fed by no amplifier, mixer table or processor.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 */
	public SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel) {
		this(pos, kind, channel, 0, 0);
	}
}
