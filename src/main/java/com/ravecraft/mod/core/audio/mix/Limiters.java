package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.signal.HopOut;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The limiters of the outputs some streams leave by. As {@link Sidechains}, each holds only buses that crossed as many
 * tables: so, in tables cabled in a loop, none ever waits for a sum that waits for it.
 */
final class Limiters {
	private final double sampleRate;
	private final int blockSamples;
	private final TableMix.Taps taps;
	private Map<Key, LimiterRender> renders = Map.of();

	/**
	 * No output yet.
	 *
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param taps the gauges to feed
	 */
	Limiters(double sampleRate, int blockSamples, TableMix.Taps taps) {
		this.sampleRate = sampleRate;
		this.blockSamples = blockSamples;
		this.taps = taps;
	}

	/** Gives each bus its limiter; a Matrix has none. An output already there keeps its limiter as it is. */
	void wire(Collection<BusRender> buses) {
		Map<Key, List<BusRender>> held = new HashMap<>();
		buses.stream().filter(bus -> !bus.key().out().isMatrix()).forEach(bus -> held.computeIfAbsent(Key.of(bus.signal()), key -> new ArrayList<>()).add(bus));
		Map<Key, LimiterRender> next = new HashMap<>();
		held.forEach((key, holds) -> {
			LimiterRender render = renders.containsKey(key) ? renders.get(key)
					: new LimiterRender(sampleRate, blockSamples, taps.gauge(key.output()));
			render.wire(holds);
			holds.forEach(bus -> bus.limiter(render));
			next.put(key, render);
		});
		renders = next;
	}

	/** An output, the left Master side for both, and how many tables what leaves by it crossed at most. */
	// shortcut: Master sides that crossed a different number of tables are limited apart; link them if such cabling is used
	private record Key(BusKey output, int depth) {
		static Key of(MixSignal.Bus bus) {
			BusKey key = bus.key();
			return new Key(key.out() == HopOut.MASTER_R ? new BusKey(key.block(), HopOut.MASTER_L, key.slot()) : key,
					MixSignal.depth(bus));
		}
	}
}
