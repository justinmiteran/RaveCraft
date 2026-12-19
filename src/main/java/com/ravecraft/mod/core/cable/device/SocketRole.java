package com.ravecraft.mod.core.cable.device;

/**
 * What one socket of a device does.
 *
 * @param port what it is for
 * @param number the amplifier channel (0 for A, 1 for B), or the number of the voie, Aux or Matrix, from 0; 0 elsewhere
 * @param side the side of the pair it carries
 */
public record SocketRole(Port port, int number, Side side) {
}
