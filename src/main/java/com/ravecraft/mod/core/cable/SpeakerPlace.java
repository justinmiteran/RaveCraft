package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;

/**
 * Where a speaker is and what it is.
 *
 * @param pos its block
 * @param kind its model
 * @param channel the channel it plays
 * @param gainDb the gain of the amplifiers feeding it, in decibels; 0 without amplifier
 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier, above 1 it clips
 */
public record SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb, double drive) {
	/**
	 * A speaker that is not overloaded.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 * @param gainDb the gain of the amplifiers feeding it, in decibels
	 */
	public SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb) {
		this(pos, kind, channel, gainDb, 0);
	}

	/**
	 * A speaker no amplifier feeds.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 */
	public SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel) {
		this(pos, kind, channel, 0, 0);
	}
}
