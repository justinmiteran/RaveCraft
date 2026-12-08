package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.occlusion.TraceBudget;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;

/**
 * What the room probes of one tick share: the tick, the settings, the budget, and whether the sound view shows the
 * rooms.
 *
 * @param tick the reverb scheduler's tick
 * @param reverb the reverb settings in force
 * @param budget the voxels left this tick
 * @param rays how many rays a probe casts
 * @param rayLength how far a ray goes, in blocks
 * @param showRooms whether the sound view shows the rooms
 */
record Pass(long tick, ReverbSettings reverb, TraceBudget budget, int rays, double rayLength, boolean showRooms) {
}
