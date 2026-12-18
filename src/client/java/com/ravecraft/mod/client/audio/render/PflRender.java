package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.GainRamp;
import com.ravecraft.mod.core.audio.mix.HopChain;
import com.ravecraft.mod.core.audio.mix.HopGain;
import com.ravecraft.mod.core.audio.mix.HopSettings;
import com.ravecraft.mod.core.audio.mix.PflEntries;
import com.ravecraft.mod.core.cable.Hop;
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
	/** The gain of each hop before the voie; the voie itself has none. */
	private final GainRamp[] ramps;
	/** Written on the client thread once per tick, read on the audio thread: the hops before, then the voie. */
	private volatile List<HopSettings> settings;

	/** Client thread: the render of {@code entry}. */
	PflRender(PflEntries.Entry entry) {
		this.entry = entry;
		this.hops = Stream.concat(entry.before().stream(), Stream.of(entry.at())).toList();
		this.chains = new HopChain[hops.size()];
		this.ramps = new GainRamp[hops.size()];
		for (int i = 0; i < hops.size(); i++) {
			chains[i] = new HopChain(StreamFormat.SAMPLE_RATE);
			ramps[i] = new GainRamp();
		}
		this.settings = hops.stream().map(hop -> HopSettings.DEFAULT).toList();
	}

	/** Client thread: reads the settings of each hop's tables in {@code level}. */
	void read(ClientLevel level) {
		settings = hops.stream().map(hop -> TableSettings.read(level, hop)).toList();
	}

	/**
	 * Audio thread: runs {@code samples} through the hops before the voie, then the voie's filters.
	 *
	 * @param samples the stream's channel the entry starts from, processed in place
	 * @param count the samples
	 */
	// shortcut: a table crossed before the voie adds no reverb to the headphones; add it if players miss it
	void process(float[] samples, int count) {
		List<HopSettings> now = settings;
		int last = chains.length - 1;
		for (int i = 0; i < last; i++) {
			HopSettings hop = now.get(i);
			chains[i].filter(samples, count, hop.voie());
			ramps[i].apply(samples, count, HopGain.of(hop.voie(), hops.get(i), hop.aux(), hop.master()));
		}
		chains[last].filter(samples, count, now.get(last).voie());
	}
}
