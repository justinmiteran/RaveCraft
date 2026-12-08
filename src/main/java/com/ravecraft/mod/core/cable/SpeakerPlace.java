package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.SpeakerKind;

/**
 * Where a speaker is and what it is.
 *
 * @param pos its block
 * @param kind its model
 */
public record SpeakerPlace(DevicePos pos, SpeakerKind kind) {
}
