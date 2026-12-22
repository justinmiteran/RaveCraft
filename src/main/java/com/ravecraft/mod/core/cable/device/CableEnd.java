package com.ravecraft.mod.core.cable.device;

/**
 * Where one end of a new cable goes.
 *
 * @param socket the socket it plugs into
 * @param device the device that socket belongs to
 */
public record CableEnd(SocketRef socket, Device device) {
}
