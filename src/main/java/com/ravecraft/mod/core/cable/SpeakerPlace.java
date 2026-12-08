package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;

/**
 * Where a speaker is and what it is.
 *
 * @param pos its block
 * @param kind its model
 * @param channel the channel it plays
 */
public record SpeakerPlace(DevicePos pos, SpeakerKind kind, OutputChannel channel) {
}
