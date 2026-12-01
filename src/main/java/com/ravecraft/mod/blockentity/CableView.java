package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.DevicePos;

/**
 * A cable as one of its two devices sees it.
 *
 * @param socket the socket it fills on this device
 * @param otherEnd the device at its other end
 * @param from where it leaves this device
 * @param to where it reaches the other one
 * @param color its colour as 0xRRGGBB, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
 * @param draws whether this end is the one that draws it
 */
public record CableView(int socket, DevicePos otherEnd, Vec from, Vec to, int color, boolean draws) {
}
