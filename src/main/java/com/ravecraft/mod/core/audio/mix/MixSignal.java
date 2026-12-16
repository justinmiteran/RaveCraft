package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.ArrayList;
import java.util.Collection;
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
	 * A table output, summing what reaches it.
	 *
	 * @param key the output
	 * @param crossings what it sums
	 */
	record Bus(BusKey key, Set<Crossing> crossings) implements MixSignal {
		/**
		 * Copies the crossings.
		 *
		 * @param key the output
		 * @param crossings what it sums
		 */
		public Bus {
			crossings = Set.copyOf(crossings);
		}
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
	 * @param slot the Aux inside the block, 0 for the Master
	 */
	record BusKey(DevicePos block, HopOut out, int slot) {
		/**
		 * The output a hop leaves by.
		 *
		 * @param hop the hop
		 * @return its output
		 */
		static BusKey of(Hop hop) {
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
		private Hop last() {
			return path.hops().getLast();
		}

		private Feed withoutLast() {
			return new Feed(session, new RoutedPath(path.start(), path.hops().subList(0, path.hops().size() - 1)));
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
	 * Every table output crossed by some paths.
	 *
	 * @param paths the paths
	 * @return the outputs
	 */
	static Set<BusKey> buses(Collection<RoutedPath> paths) {
		Set<BusKey> buses = new HashSet<>();
		paths.forEach(path -> path.hops().forEach(hop -> buses.add(BusKey.of(hop))));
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
			case Bus bus -> 1 + bus.crossings().stream().mapToInt(crossing -> depth(crossing.from())).max().orElse(0);
		};
	}

	/**
	 * The signals of distinct paths. Paths that leave by the same crossing share the signal that enters it. Each call
	 * removes a hop, and a path has at most {@code MixPaths.MAX_HOPS}.
	 */
	private static Set<MixSignal> summed(Set<Feed> feeds) {
		Set<MixSignal> signals = new LinkedHashSet<>();
		Map<BusKey, Map<Hop, Set<Feed>>> entering = new LinkedHashMap<>();
		for (Feed feed : feeds) {
			if (feed.path().hops().isEmpty()) {
				signals.add(new Stream(feed.session(), feed.path().start()));
			} else {
				entering.computeIfAbsent(BusKey.of(feed.last()), key -> new LinkedHashMap<>())
						.computeIfAbsent(feed.last(), hop -> new LinkedHashSet<>()).add(feed.withoutLast());
			}
		}
		entering.forEach((key, hops) -> {
			Set<Crossing> crossings = new HashSet<>();
			hops.forEach((hop, before) -> summed(before).forEach(from -> crossings.add(new Crossing(hop, from))));
			signals.add(new Bus(key, crossings));
		});
		return signals;
	}
}
