package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;

/**
 * A cable as one of its two devices sees it.
 *
 * @param socket the socket it fills on this device
 * @param otherEnd the device at its other end
 * @param from where it leaves this device
 * @param to where it reaches the other one
 * @param color its colour as 0xRRGGBB, or {@link com.ravecraft.mod.core.cable.clip.Segment#NO_COLOR}
 * @param draws whether this end is the one that draws it
 * @param clips the clips holding it, ordered from {@code from} to {@code to}
 * @param loose whether it is a loose cable: {@code otherEnd} is then the device itself, {@code to} the spot of its
 *        free end, and {@code clips} all its clips, the free end last
 */
public record CableView(int socket, DevicePos otherEnd, Vec from, Vec to, int color, boolean draws,
		List<Clip> clips, boolean loose) {
}
