package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import org.jspecify.annotations.Nullable;

/**
 * What every output of one audio step is rendered with.
 *
 * @param settings the acoustic settings
 * @param now the step's time, in ms
 * @param dt the time since the last step, in ms, capped
 * @param volume the player's volume
 * @param filter whether the acoustic filters run
 * @param reverb whether the reverb sends are routed
 * @param chorus the underwater chorus, or null
 * @param headHighLossDb the treble loss of the medium around the head, smoothed
 * @param headBlur how much that medium blurs the direction of a sound
 */
record StepMix(AcousticSettings settings, long now, double dt, float volume, boolean filter, boolean reverb,
		@Nullable FluidReverb chorus, double headHighLossDb, double headBlur) {
}
