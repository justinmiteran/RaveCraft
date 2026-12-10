package com.ravecraft.mod.world.cable;

import net.minecraft.core.BlockPos;

/**
 * A loaded speaker of a media player, with the output socket its chain hangs on.
 *
 * @param pos the speaker
 * @param socket the output socket of the media player, 0 or 1
 * @param gainDb the gain of the amplifiers feeding it, in decibels
 * @param drive the load of its amplifier channel over what it can deliver; 0 without amplifier
 */
public record SocketSpeaker(BlockPos pos, int socket, double gainDb, double drive) {
}
