package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.Equalizer;
import com.ravecraft.mod.core.acoustics.SoftClip;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionFilter;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.radiation.RadiationFilter;
import com.ravecraft.mod.core.acoustics.reverb.Chorus;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.audio.StreamFormat;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The sound source of an output with everything that shapes it, in one piece: when the player that carries it stops
 * while another plays on the same speakers, the voice moves to the output of the other without a gap. Audio thread
 * only.
 */
final class OutputVoice {
	@Nullable AlSource source;
	/** The sessions that a mixer table sums into it; none: it plays its channel of its own session. */
	List<RenderSession> fedBy = List.of();
	/** The number of the next block of the mix it queues. */
	long nextBlock;
	/** Its fade-in, from 0 to 1. */
	double fade = 1;
	/** Fades the reverb send between slots when the output's slot changes. */
	final SendRoute route = new SendRoute();
	private @Nullable Equalizer eq;
	/** The profile {@code eq} was built for. */
	private @Nullable DeviceProfile eqProfile;
	private RadiationFilter radiationFilter = new RadiationFilter(StreamFormat.SAMPLE_RATE);
	private OcclusionFilter occlusionFilter = new OcclusionFilter(StreamFormat.SAMPLE_RATE);
	private Chorus chorus = new Chorus(StreamFormat.SAMPLE_RATE);

	/** Whether it plays the sum of a mixer table. */
	boolean onTable() {
		return !fedBy.isEmpty();
	}

	/** How many streams are summed in it. */
	int streams() {
		return Math.max(1, fedBy.size());
	}

	/** The volume of the loudest player that feeds it. */
	double loudest() {
		double loudest = 0;
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int i = 0; i < fedBy.size(); i++) {
			loudest = Math.max(loudest, fedBy.get(i).level);
		}
		return loudest;
	}

	/** Whether its source plays. */
	boolean sounds() {
		return source != null && source.started();
	}

	/** Builds the equalizer of {@code profile}, unless it already has it. */
	void configure(DeviceProfile profile) {
		if (eq == null || eqProfile != profile) {
			eq = new Equalizer(StreamFormat.SAMPLE_RATE, profile);
			eqProfile = profile;
		}
	}

	/** Forgets what its filters heard, before it gets a source again. */
	void resetFilters() {
		radiationFilter = new RadiationFilter(StreamFormat.SAMPLE_RATE);
		occlusionFilter = new OcclusionFilter(StreamFormat.SAMPLE_RATE);
		chorus = new Chorus(StreamFormat.SAMPLE_RATE);
		eq = null;
	}

	/**
	 * Runs one block in place through the equalizer, the soft clip of the amplifier, the filter of the listener's
	 * direction, the occlusion low-pass, then the underwater chorus when given.
	 *
	 * @param samples the block
	 * @param drive the overload of the amplifier, 0 when none
	 * @param radiation what the listener's direction does to the sound
	 * @param highLossDb the treble loss, in dB
	 * @param fluid the chorus, or null
	 */
	void shape(float[] samples, double drive, BandGains radiation, double highLossDb, @Nullable FluidReverb fluid) {
		if (eq != null) {
			eq.process(samples, samples.length);
		}
		SoftClip.process(samples, samples.length, drive);
		radiationFilter.process(samples, samples.length, radiation);
		occlusionFilter.process(samples, samples.length, highLossDb);
		chorus.process(samples, samples.length, fluid);
	}
}
