package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Bus;
import com.ravecraft.mod.core.audio.mix.MixSignal.Crossing;
import com.ravecraft.mod.core.audio.mix.MixSignal.Stream;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The gates and compressors of the voies some streams cross. Each listens only to signals that crossed as many tables:
 * so, in tables cabled in a loop, none ever waits for a sum that waits for it.
 */
// shortcut: a player and another table cabled into the same voie are gated and compressed apart, and the screen shows the
// last of the two; link them if players mix both on one voie
final class Sidechains {
	private final double sampleRate;
	private final int blockSamples;
	private final TableMix.Taps taps;
	private Map<Key, SidechainRender> renders = Map.of();

	/**
	 * No voie yet.
	 *
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param taps the gauges to feed
	 */
	Sidechains(double sampleRate, int blockSamples, TableMix.Taps taps) {
		this.sampleRate = sampleRate;
		this.blockSamples = blockSamples;
		this.taps = taps;
	}

	/**
	 * Listens to what enters the voies now. A voie already there keeps its gate and its compressor as they are.
	 *
	 * @param buses every table output that plays
	 * @param renderOf how each signal renders
	 */
	void wire(Collection<Bus> buses, Function<MixSignal, SignalRender> renderOf) {
		Map<Key, Set<SidechainRender.Source>> sources = new LinkedHashMap<>();
		Map<Key, Hop> hops = new HashMap<>();
		buses.forEach(bus -> bus.crossings().forEach(crossing -> {
			Key key = Key.of(crossing);
			hops.put(key, crossing.hop());
			sources.computeIfAbsent(key, added -> new LinkedHashSet<>())
					.add(new SidechainRender.Source(crossing.hop().side(), renderOf.apply(crossing.from())));
		}));
		Map<Key, SidechainRender> next = new HashMap<>();
		sources.forEach((key, entering) -> {
			Hop hop = hops.get(key);
			SidechainRender render = renders.containsKey(key) ? renders.get(key)
					: new SidechainRender(hop, sampleRate, blockSamples, taps.gauge(hop));
			render.wire(hop, entering);
			next.put(key, render);
		});
		renders = next;
	}

	/** The gate and compressor of a crossing wired last. */
	SidechainRender of(Crossing crossing) {
		return renders.get(Key.of(crossing));
	}

	/** A voie, and how many tables what enters it crossed at most. */
	private record Key(DevicePos block, int voie, int depth) {
		static Key of(Crossing crossing) {
			return new Key(crossing.hop().voieBlock(), crossing.hop().voie(), depth(crossing.from()));
		}

		private static int depth(MixSignal signal) {
			return switch (signal) {
				case Stream stream -> 0;
				case Bus bus -> 1 + bus.crossings().stream().mapToInt(crossing -> depth(crossing.from())).max().orElse(0);
			};
		}
	}
}
