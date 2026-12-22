package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.cable.DevicePos;

/** The level of the music the linked speakers play, for the meters of the amplifiers feeding them. */
public final class AmpLevels {
	private final AcousticRenderer renderer;

	AmpLevels(AcousticRenderer renderer) {
		this.renderer = renderer;
	}

	/**
	 * Client thread: the level of the signal a linked speaker gets.
	 *
	 * @param speaker the speaker
	 * @return the peak of the loudest stream it plays, before its amplifier; 0 when it is silent here
	 */
	public float level(DevicePos speaker) {
		float loudest = 0;
		for (RenderOutput output : renderer.outputs()) {
			if (output.paths.feed(speaker)) {
				loudest = Math.max(loudest, output.level());
			}
		}
		return loudest;
	}
}
