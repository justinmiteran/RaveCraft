package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;

/**
 * A speaker the signal of a media player reaches and that sounds.
 *
 * @param pos the speaker
 * @param output the player's output feeding it: 0 = left, 1 = right
 * @param step 1 for the first speaker on that output, 2 for the next… (amplifiers take no step)
 * @param gainDb the gain of the amplifiers on its way, in decibels; negative infinity for a channel set to off
 * @param source the output socket the signal last left: the player's, or the amplifier output it hangs from
 * @param band what the system processors on its way let through, {@link ProcessorBand#NONE} when it crossed none
 */
public record Fed(DevicePos pos, int output, int step, double gainDb, SocketRef source, ProcessorBand band) {
}
