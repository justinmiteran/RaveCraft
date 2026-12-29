package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.Equalizer;
import com.ravecraft.mod.core.dsp.SoftClip;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionFilter;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.radiation.RadiationFilter;
import com.ravecraft.mod.core.acoustics.reverb.Chorus;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.Dynamics;
import com.ravecraft.mod.core.audio.mix.PeakLimiter;
import com.ravecraft.mod.core.audio.mix.Peaks;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.dsp.Limiter;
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
	/** The limiter of the processor output it plays behind, and its settings, rebuilt only when the band changes. */
	private PeakLimiter limiter = new PeakLimiter(StreamFormat.SAMPLE_RATE);
	private ProcessorBand band = ProcessorBand.NONE;
	private Limiter limit = Limiter.DEFAULT;
	/** The amplitude a sample of 1 stands for at the processor output the limiter sits on. */
	private double unit = 1;
	/** Sized to the block on first use, so the limiter allocates nothing per block. */
	private float[] peaks = new float[0];
	private float[] gains = new float[0];
	private double reductionDb;
	/** The peak of the last block as its processor output sends it: after the band, the gain and the limiter. */
	private float sentPeak;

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

	/**
	 * Builds the equalizer of {@code profile} and the limiter of {@code processor}, unless it already has them. Both
	 * are compared by value: the client thread makes a new, equal profile each tick.
	 */
	void configure(DeviceProfile profile, ProcessorBand processor) {
		if (eq == null || !profile.equals(eqProfile)) {
			eq = new Equalizer(StreamFormat.SAMPLE_RATE, profile);
			eqProfile = profile;
		}
		if (!processor.equals(band)) {
			band = processor;
			// shortcut: the release is saved and sent but not in the band, so every limiter uses the default; upgrade by adding it to ProcessorBand.
			limit = new Limiter(processor.limiting(), processor.limitDb(), Limiter.DEFAULT.releaseMs());
			unit = Decibels.toAmplitude(processor.gainDb());
		}
	}

	/** How far its limiter turned the last block down, in dB; 0 when it has none. */
	double reductionDb() {
		return reductionDb;
	}

	/** The peak its processor output sent with the last block; the block's own peak when it plays behind none. */
	float sentPeak() {
		return sentPeak;
	}

	/** Forgets what its filters heard, before it gets a source again. */
	void resetFilters() {
		radiationFilter = new RadiationFilter(StreamFormat.SAMPLE_RATE);
		occlusionFilter = new OcclusionFilter(StreamFormat.SAMPLE_RATE);
		chorus = new Chorus(StreamFormat.SAMPLE_RATE);
		limiter = new PeakLimiter(StreamFormat.SAMPLE_RATE);
		eq = null;
	}

	/**
	 * Runs one block in place through the equalizer, the limiter of its processor, the soft clip of the amplifier, the filter of the listener's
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
		limit(samples);
		sentPeak = Peaks.of(samples) * (float) unit;
		SoftClip.process(samples, samples.length, drive);
		radiationFilter.process(samples, samples.length, radiation);
		occlusionFilter.process(samples, samples.length, highLossDb);
		chorus.process(samples, samples.length, fluid);
	}

	/** Turns the block down to the limiter's threshold; skipped while the limiter is off and at rest. */
	private void limit(float[] samples) {
		if (limiter.idle(limit)) {
			reductionDb = 0;
			return;
		}
		int count = samples.length;
		if (peaks.length < count) {
			peaks = new float[count];
			gains = new float[count];
		}
		for (int i = 0; i < count; i++) {
			peaks[i] = Math.abs(samples[i]);
		}
		limiter.gains(peaks, count, limit, unit, gains);
		Dynamics.apply(gains, samples, count);
		reductionDb = limiter.reductionDb();
	}
}
