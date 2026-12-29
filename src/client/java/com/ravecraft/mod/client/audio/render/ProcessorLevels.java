package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;

/** The level of the music each output of a system processor sends, and how far its limiter turns it down. */
public final class ProcessorLevels {
	private final AcousticRenderer renderer;

	ProcessorLevels(AcousticRenderer renderer) {
		this.renderer = renderer;
	}

	/**
	 * Client thread: the level of the signal an output of a processor sends to the speakers heard here.
	 *
	 * @param processor the processor
	 * @param output its output, from 0
	 * @return the loudest peak it sends to the speakers heard here, after its band, its gain and its limiter (the band
	 *     is read after the speakers' own equalizer, which runs in the same pass); 0 when none is heard
	 */
	public float level(DevicePos processor, int output) {
		float loudest = 0;
		for (RenderOutput played : renderer.outputs()) {
			if (behind(played, processor, output)) {
				// shortcut: the peak is read after the speaker's own equalizer, which runs in the same pass as the
				// processor's cuts, so the meter shows the band as that speaker plays it; split the equalizer if the
				// meter must read the processor alone (several speaker kinds on one output).
				loudest = Math.max(loudest, played.sent());
			}
		}
		return loudest;
	}

	/**
	 * Client thread: how far the limiter of an output of a processor turns its speakers down.
	 *
	 * @param processor the processor
	 * @param output its output, from 0
	 * @return the largest reduction of the last block among its speakers, in decibels; 0 when none is heard
	 */
	public double reductionDb(DevicePos processor, int output) {
		double most = 0;
		for (RenderOutput played : renderer.outputs()) {
			if (behind(played, processor, output) && played.sounding) {
				// The voice that plays its speakers may be another session's, which limits for both.
				most = Math.max(most, played.playing().reductionDb);
			}
		}
		return most;
	}

	/** Whether the speakers of {@code played} get their signal from that output of that processor. */
	private static boolean behind(RenderOutput played, DevicePos processor, int output) {
		ProcessorBand band = played.band;
		return band.present() && band.output() == output && band.processor().equals(processor);
	}
}
