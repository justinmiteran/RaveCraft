package com.ravecraft.mod.core.cable;

/**
 * A speaker the signal of a media player reaches.
 *
 * @param pos the speaker
 * @param output the player's output feeding it: 0 = left, 1 = right
 * @param step 1 for the first speaker on that output, 2 for the next…
 */
public record Fed(DevicePos pos, int output, int step) {
}
