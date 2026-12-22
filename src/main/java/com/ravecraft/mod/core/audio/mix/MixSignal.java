package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a signal is made of: the channel of a stream, or the output of a mixer table that sums its crossings. Two
 * signals are equal when the same paths make them, so tables cabled in a loop give separate buses, never a feedback.
 */
public sealed interface MixSignal {
	/**
	 * A channel of a stream.
	 *
	 * @param session the stream's session
	 * @param start the channel
	 */
	record Stream(int session, OutputChannel start) implements MixSignal {
	}

	/**
	 * A table output, summing what reaches it: crossings of voies, or other outputs of its table for a Matrix.
	 *
	 * @param key the output
	 * @param crossings the crossings it sums; none for a Matrix
	 * @param sources the outputs a Matrix takes; none for another output
	 */
	record Bus(BusKey key, Set<Crossing> crossings, Set<Source> sources) implements MixSignal {
		/**
		 * Copies what it sums.
		 *
		 * @param key the output
		 * @param crossings the crossings it sums
		 * @param sources the outputs a Matrix takes
		 */
		public Bus {
			crossings = Set.copyOf(crossings);
			sources = Set.copyOf(sources);
		}
	}

	/**
	 * An output of the table that a Matrix takes.
	 *
	 * @param aux the Aux of the table, from 0; -1 for the Master
	 * @param bus what that output sums
	 */
	record Source(int aux, Bus bus) {
	}

	/**
	 * A signal entering a voie and leaving by a table output.
	 *
	 * @param hop the crossing
	 * @param from the signal that enters
	 */
	record Crossing(Hop hop, MixSignal from) {
	}

	/**
	 * An output of a table.
	 *
	 * @param block the block that holds it
	 * @param out which output
	 * @param slot the Aux or the Matrix inside the block, 0 for the Master
	 */
	record BusKey(DevicePos block, HopOut out, int slot) {
		/**
		 * The output a hop leaves by.
		 *
		 * @param hop the hop
		 * @return its output
		 */
		public static BusKey of(Hop hop) {
			return new BusKey(hop.outBlock(), hop.out(), hop.outSlot());
		}
	}

	/**
	 * A path taken by a stream.
	 *
	 * @param session the stream's session
	 * @param path the path
	 */
	record Feed(int session, RoutedPath path) {
		/**
		 * Makes the path {@linkplain RoutedPath#bare() bare}, so that a table that grows changes no signal.
		 *
		 * @param session the stream's session
		 * @param path the path
		 */
		public Feed {
			path = path.bare();
		}

		private Hop last() {
			return path.hops().getLast();
		}

		private Feed withoutLast() {
			return new Feed(session, new RoutedPath(path.start(), path.hops().subList(0, path.hops().size() - 1)));
		}

		/** The same path, leaving the last table by another output. */
		private Feed by(Hop tap) {
			List<Hop> hops = new ArrayList<>(withoutLast().path.hops());
			hops.add(tap);
			return new Feed(session, new RoutedPath(path.start(), hops));
		}
	}

	/**
	 * The signals summed at a speaker: one per last table output, and the streams that reach it directly. A path told
	 * twice (both sockets of the speaker wired) is played twice.
	 *
	 * @param feeds the paths that end there
	 * @return the signals, equal ones repeated
	 */
	static List<MixSignal> of(Collection<Feed> feeds) {
		List<MixSignal> signals = new ArrayList<>();
		List<Feed> left = List.copyOf(feeds);
		while (!left.isEmpty()) {
			Set<Feed> once = new LinkedHashSet<>();
			left = left.stream().filter(feed -> !once.add(feed)).toList();
			signals.addAll(summed(once));
		}
		return List.copyOf(signals);
	}

	/**
	 * Every table output crossed by some paths, with those a Matrix takes.
	 *
	 * @param paths the paths
	 * @return the outputs
	 */
	static Set<BusKey> buses(Collection<RoutedPath> paths) {
		Set<BusKey> buses = new HashSet<>();
		paths.forEach(path -> path.hops().forEach(hop -> {
			buses.add(BusKey.of(hop));
			hop.taps().forEach(tap -> buses.add(BusKey.of(tap)));
		}));
		return Set.copyOf(buses);
	}

	/**
	 * How many tables a signal crossed, by its longest way.
	 *
	 * @param signal the signal
	 * @return the number of tables, 0 for a stream
	 */
	static int depth(MixSignal signal) {
		return switch (signal) {
			case Stream _ -> 0;
			case Bus bus -> Math.max(
					1 + bus.crossings().stream().mapToInt(crossing -> depth(crossing.from())).max().orElse(0),
					bus.sources().stream().mapToInt(source -> depth(source.bus())).max().orElse(0));
		};
	}

	/**
	 * The signals of distinct paths. Paths that leave by the same crossing share the signal that enters it. Each call
	 * removes a hop, and a path has at most {@code MixPaths.MAX_HOPS}.
	 */
	private static Set<MixSignal> summed(Set<Feed> feeds) {
		Set<MixSignal> signals = new LinkedHashSet<>();
		Map<BusKey, Map<Hop, Set<Feed>>> entering = new LinkedHashMap<>();
		Map<BusKey, Set<Feed>> matrices = new LinkedHashMap<>();
		for (Feed feed : feeds) {
			if (feed.path().hops().isEmpty()) {
				signals.add(new Stream(feed.session(), feed.path().start()));
			} else if (feed.last().out().isMatrix()) {
				matrices.computeIfAbsent(BusKey.of(feed.last()), key -> new LinkedHashSet<>()).add(feed);
			} else {
				entering.computeIfAbsent(BusKey.of(feed.last()), key -> new LinkedHashMap<>())
						.computeIfAbsent(feed.last(), hop -> new LinkedHashSet<>()).add(feed.withoutLast());
			}
		}
		entering.forEach((key, hops) -> {
			Set<Crossing> crossings = new HashSet<>();
			hops.forEach((hop, before) -> summed(before).forEach(from -> crossings.add(new Crossing(hop, from))));
			signals.add(new Bus(key, crossings, Set.of()));
		});
		matrices.forEach((key, reaching) -> signals.add(new Bus(key, Set.of(), sources(reaching))));
		return signals;
	}

	/** The outputs of its table that a Matrix takes, made of the paths that reach it. */
	private static Set<Source> sources(Set<Feed> reaching) {
		Map<BusKey, Set<Feed>> tapped = new LinkedHashMap<>();
		Map<BusKey, Integer> auxes = new HashMap<>();
		reaching.forEach(feed -> feed.last().taps().forEach(tap -> {
			tapped.computeIfAbsent(BusKey.of(tap), key -> new LinkedHashSet<>()).add(feed.by(tap));
			auxes.put(BusKey.of(tap), tap.send());
		}));
		Set<Source> sources = new HashSet<>();
		tapped.forEach((key, feeds) -> summed(feeds).forEach(signal -> sources.add(new Source(auxes.get(key), (Bus) signal))));
		return sources;
	}
}
