package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * One cable as it hangs.
 *
 * @param points its points, in the world
 * @param color its colour as 0xRRGGBB
 * @param from its socket on the drawing device
 * @param to its socket on the other device
 * @param otherEnd the other device's block
 * @param held its clips and how they sit
 * @param tail where a loose cable's tail ends and its plug starts, or null when the cable is plugged at both ends
 */
record HangingCable(List<Vec> points, int color, Vec from, Vec to, BlockPos otherEnd, ClippedCable.Held held,
		@Nullable LooseTail tail) {
}
