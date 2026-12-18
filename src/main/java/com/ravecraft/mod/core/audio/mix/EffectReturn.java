package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.mixer.EffectSettings;

/**
 * An effect of a table as one of its outputs plays it.
 *
 * @param block the block that holds it
 * @param slot its place in the block, from 0
 * @param effect its settings
 * @param returnDb how much of it this output plays, a {@link com.ravecraft.mod.core.mixer.DbStep}
 */
public record EffectReturn(DevicePos block, int slot, EffectSettings effect, int returnDb) {
}
