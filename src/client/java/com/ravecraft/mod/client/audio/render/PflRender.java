package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.Dynamics;
import com.ravecraft.mod.core.audio.mix.GainRamp;
import com.ravecraft.mod.core.audio.mix.HopChain;
import com.ravecraft.mod.core.audio.mix.PflEntries;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * One signal of the headphones: the stream's channel through the tables before a voie, then the voie's filters only,
 * before its fader. Its settings are published once per client tick.
 */
final class PflRender {
	final PflEntries.Entry entry;
	private final List<Hop> hops;
	private final HopChain[] chains;
	private final Dynamics[] dynamics;
	private final float[] peaks = new float[StreamFormat.CHUNK_SAMPLES];
	private final float[] gains = new float[StreamFormat.CHUNK_SAMPLES];
	/** The gain of each hop before the voie; the voie itself has none. */
	private final GainRamp[] ramps;
	/** Written on the client thread once per tick, read on the audio thread: the hops before, then the voie. */
	private volatile List<Crossing> settings;

	/** Client thread: the render of {@code entry}. */
	PflRender(PflEntries.Entry entry) {
		this.entry = entry;
		this.hops = Stream.concat(entry.before().stream(), Stream.of(entry.at())).toList();
		this.chains = new HopChain[hops.size()];
		this.dynamics = new Dynamics[hops.size()];
		this.ramps = new GainRamp[hops.size()];
		for (int i = 0; i < hops.size(); i++) {
			chains[i] = new HopChain(StreamFormat.SAMPLE_RATE);
			dynamics[i] = new Dynamics(StreamFormat.SAMPLE_RATE);
			ramps[i] = new GainRamp();
		}
		this.settings = hops.stream().map(hop -> new Crossing(VoieSettings.DEFAULT, 0)).toList();
	}

	/** Client thread: reads the settings of each hop's tables in {@code level}. */
	void read(ClientLevel level) {
		settings = hops.stream().map(hop -> new Crossing(TableSettings.read(level, hop).voie(), TableSettings.gain(level, hop)))
				.toList();
	}

	/**
	 * Audio thread: runs {@code samples} through the hops before the voie, then the voie's filters.
	 *
	 * @param samples the stream's channel the entry starts from, processed in place
	 * @param count the samples
	 * @param level the volume the stream's player plays at, which the gates and the compressors count
	 */
	// shortcut: a table crossed before the voie adds no reverb to the headphones, nor the equalizer and the
	// limiter of its output; add them if players miss them
	void process(float[] samples, int count, double level) {
		List<Crossing> now = settings;
		int last = chains.length - 1;
		for (int i = 0; i < last; i++) {
			Crossing hop = now.get(i);
			treat(i, samples, count, hop.voie(), level);
			ramps[i].apply(samples, count, hop.gain());
		}
		treat(last, samples, count, now.get(last).voie(), level);
	}

	/** Runs the samples through the voie of a hop, before its fader. */
	// shortcut: in the headphones each signal is gated and compressed alone, sides not linked; share the table's gains if
	// players hear the difference
	private void treat(int hop, float[] samples, int count, VoieSettings voie, double level) {
		chains[hop].input(samples, count, voie);
		if (!dynamics[hop].idle(voie.processing())) {
			for (int i = 0; i < count; i++) {
				peaks[i] = Math.abs(samples[i]);
			}
			dynamics[hop].gains(peaks, count, voie.processing(), level, gains);
			Dynamics.apply(gains, samples, count);
		}
		chains[hop].equalize(samples, count, voie);
	}

	/**
	 * What a hop reads from its tables.
	 *
	 * @param voie the voie it enters
	 * @param gain its gain after the voie's filters
	 */
	private record Crossing(VoieSettings voie, double gain) {
	}
}
