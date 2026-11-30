package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;

/**
 * A clip holding a cable against a block.
 *
 * @param host the block the clip is fixed to
 * @param face the face of that block it sits on
 * @param spot where the cable passes, in the world
 */
public record Clip(DevicePos host, ClipFace face, Vec spot) {
}
