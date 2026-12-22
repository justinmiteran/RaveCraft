package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.Bus;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.audio.mix.MixSignal.Stream;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieGauge;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The mixer tables some streams cross: the streams are summed at each table output, block by block, and every speaker
 * group takes the sum that reaches it. Wiring it again keeps the filters, the effects and the blocks of what did not
 * change. Rendering never allocates. Not thread-safe: the audio thread wires it and renders it.
 *
 * @param <K> what names a speaker group
 */
public final class TableMix<K> {
	private final double sampleRate;
	private final int blockSamples;
	private final Taps taps;
	private final Sidechains sidechains;
	private final Limiters limiters;
	private List<BusRender> buses = List.of();
	private Map<K, SinkRender> sinks = Map.of();
	/** The sinks again: the audio thread walks a list without allocating. */
	private List<SinkRender> order = List.of();

	/** The meters the tables feed. */
	public interface Taps {
		/**
		 * The meter of the voie a crossing enters.
		 *
		 * @param hop the crossing
		 * @return its meter
		 */
		PeakHold voie(Hop hop);

		/**
		 * The meter of a table output.
		 *
		 * @param bus the output
		 * @return its meter
		 */
		PeakHold out(BusKey bus);

		/**
		 * What shows the gate and the compressor of the voie a crossing enters.
		 *
		 * @param hop the crossing
		 * @return its gauge
		 */
		VoieGauge gauge(Hop hop);

		/**
		 * What shows the limiter of a table output.
		 *
		 * @param bus the output, the left side for the Master
		 * @return its gauge
		 */
		VoieGauge gauge(BusKey bus);
	}

	/** What one block is rendered from. */
	public interface Input {
		/**
		 * The block of a stream, already at its player's level.
		 *
		 * @param session the stream's session
		 * @return its block, or null when it plays nothing
		 */
		@Nullable MixBus block(int session);

		/**
		 * The loudest level of a player across the block.
		 *
		 * @param session the stream's session
		 * @return the level, in units of the mix
		 */
		double level(int session);

		/**
		 * The volume that a level of 1 stands for, which the meters read.
		 *
		 * @return the volume, from 0 to 1
		 */
		double unit();

		/**
		 * The settings of a crossing.
		 *
		 * @param hop the crossing
		 * @return its settings, or null when they are not read now: the last ones stay
		 */
		@Nullable HopSettings settings(Hop hop);

		/**
		 * What a Matrix takes from its table.
		 *
		 * @param key the Matrix output
		 * @return its settings, or null when they are not read now: the last ones stay
		 */
		@Nullable MatrixSettings matrix(BusKey key);

		/**
		 * The effects that the Master or an Aux plays.
		 *
		 * @param key the output
		 * @return the effects of its table in order, or null when they are not read now: the last ones stay
		 */
		@Nullable List<EffectReturn> effects(BusKey key);
	}

	/**
	 * A mix of nothing.
	 *
	 * @param sampleRate the streams' sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param taps the meters to feed
	 */
	public TableMix(double sampleRate, int blockSamples, Taps taps) {
		this.sampleRate = sampleRate;
		this.blockSamples = blockSamples;
		this.taps = taps;
		this.sidechains = new Sidechains(sampleRate, blockSamples, taps);
		this.limiters = new Limiters(sampleRate, blockSamples, taps);
	}

	/**
	 * Cables the tables again.
	 *
	 * @param feeds the paths that reach each speaker group; a group already there keeps its blocks
	 */
	public void wire(Map<K, ? extends Collection<Feed>> feeds) {
		Map<K, List<MixSignal>> signals = new HashMap<>();
		Set<Bus> wanted = new LinkedHashSet<>();
		feeds.forEach((key, paths) -> {
			List<MixSignal> reaching = MixSignal.of(paths);
			signals.put(key, reaching);
			reaching.forEach(signal -> collect(signal, wanted));
		});
		Map<Bus, BusRender> renders = claim(wanted);
		sidechains.wire(renders.keySet(), signal -> renderOf(signal, renders));
		renders.forEach((bus, render) -> {
			render.wire(bus, bus.crossings().stream()
					.map(crossing -> new BusRender.Entry(crossing.hop(), renderOf(crossing.from(), renders),
							sidechains.of(crossing)))
					.toList());
			render.take(bus.sources().stream()
					.map(source -> new BusRender.Tapped(source.aux(), renders.get(source.bus()))).toList());
		});
		limiters.wire(renders.values());
		Map<K, SinkRender> next = new HashMap<>();
		signals.forEach((key, reaching) -> {
			List<SignalRender> playing = reaching.stream().map(signal -> renderOf(signal, renders)).toList();
			SinkRender sink = sinks.containsKey(key) ? sinks.get(key) : newSink(playing);
			sink.wire(playing,
					feeds.get(key).stream().mapToInt(Feed::session).distinct().toArray());
			next.put(key, sink);
		});
		buses = List.copyOf(renders.values());
		sinks = next;
		order = List.copyOf(next.values());
	}

	/** A new group; when another plays the same signals, it starts with its blocks, as it may be there to replace it. */
	private SinkRender newSink(List<SignalRender> signals) {
		SinkRender sink = new SinkRender(blockSamples);
		sinks.values().stream().filter(other -> other.plays(signals)).findFirst().ifPresent(sink::copyBlocks);
		return sink;
	}

	/** Every bus {@code signal} is made of, itself included. */
	private static void collect(MixSignal signal, Set<Bus> found) {
		if (signal instanceof Bus bus && found.add(bus)) {
			bus.crossings().forEach(crossing -> collect(crossing.from(), found));
			bus.sources().forEach(source -> collect(source.bus(), found));
		}
	}

	/** The render of each bus: the one that played the same signal, else one of the same output, else a new one. */
	private Map<Bus, BusRender> claim(Set<Bus> wanted) {
		List<BusRender> left = new ArrayList<>(buses);
		Map<Bus, BusRender> claimed = new HashMap<>();
		for (Bus bus : wanted) {
			claim(bus, left, claimed, render -> render.signal().equals(bus));
		}
		for (Bus bus : wanted) {
			if (!claimed.containsKey(bus)) {
				claim(bus, left, claimed, render -> render.key().equals(bus.key()));
			}
			claimed.computeIfAbsent(bus, fresh -> new BusRender(fresh, sampleRate, blockSamples, taps));
		}
		return claimed;
	}

	private static void claim(Bus bus, List<BusRender> left, Map<Bus, BusRender> claimed, Predicate<BusRender> fits) {
		left.stream().filter(fits).findFirst().ifPresent(render -> {
			left.remove(render);
			claimed.put(bus, render);
		});
	}

	private static SignalRender renderOf(MixSignal signal, Map<Bus, BusRender> renders) {
		return switch (signal) {
			case Stream stream -> new StreamRender(stream.session(), stream.start());
			case Bus bus -> renders.get(bus);
		};
	}

	/**
	 * Renders a block of every speaker group. Blocks are rendered in order, each once.
	 *
	 * @param block its number
	 * @param input the streams and settings of this block
	 */
	public void render(long block, Input input) {
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int i = 0; i < order.size(); i++) {
			order.get(i).render(block, input);
		}
	}

	/**
	 * Copies a block of a speaker group, divided by {@link #level}.
	 *
	 * @param sink the group
	 * @param block the number of the block
	 * @param out where it goes; silence when it was not rendered, or left the last {@code BlockRing.SIZE}
	 */
	public void take(K sink, long block, float[] out) {
		sinks.get(sink).take(block, out);
	}

	/**
	 * The level the source of a speaker group must play a sample at.
	 *
	 * @param sink the group
	 * @param block the number of the block being played
	 * @param sample the sample being played, from the start of that block; it may lie in the next ones
	 * @return the level, in units of the mix; the last one when the block is not kept
	 */
	public double level(K sink, long block, int sample) {
		return sinks.get(sink).level(block + sample / blockSamples, sample % blockSamples);
	}

	/**
	 * How many streams a speaker group plays.
	 *
	 * @param sink the group
	 * @return the number of streams
	 */
	public int streams(K sink) {
		return sinks.get(sink).streams();
	}
}
