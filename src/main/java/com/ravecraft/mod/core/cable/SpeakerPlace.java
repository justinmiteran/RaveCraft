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
 */
public record SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel, double gainDb) {
	/**
	 * A speaker no amplifier feeds.
	 *
	 * @param pos its block
	 * @param kind its model
	 * @param channel the channel it plays
	 */
	public SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel) {
		this(pos, kind, channel, 0);
	}
}
