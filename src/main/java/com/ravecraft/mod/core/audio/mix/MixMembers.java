package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Which streams must be played together: those that meet on a table output, so that it can sum them. Mixes only ever
 * merge: splitting one would restart a playing system because someone else stopped.
 */
public final class MixMembers {
	/** The mix the others join: one that sounds, so that nothing playing restarts, then the oldest. */
	private static final Comparator<Mix> STAYING = Comparator.comparing((Mix mix) -> !mix.sounding())
			.thenComparingInt(Mix::mix);

	private MixMembers() {
	}

	/**
	 * Some streams played on one clock.
	 *
	 * @param mix its number
	 * @param sounding whether one of its sources plays
	 * @param buses the table outputs its streams cross
	 */
	public record Mix(int mix, boolean sounding, Set<BusKey> buses) {
		/**
		 * Copies the outputs.
		 *
		 * @param mix its number
		 * @param sounding whether one of its sources plays
		 * @param buses the table outputs its streams cross
		 */
		public Mix {
			buses = Set.copyOf(buses);
		}
	}

	/**
	 * The mixes that must become one.
	 *
	 * @param mixes every mix
	 * @return for each mix that goes, the one it joins, which itself stays
	 */
	public static Map<Integer, Integer> merges(List<Mix> mixes) {
		Map<Integer, Integer> joins = new HashMap<>();
		List<Mix> left = new ArrayList<>(mixes.stream().sorted(STAYING).toList());
		while (!left.isEmpty()) {
			Mix staying = left.removeFirst();
			Set<BusKey> shared = new HashSet<>(staying.buses());
			for (Mix joining = sharing(left, shared); joining != null; joining = sharing(left, shared)) {
				left.remove(joining);
				shared.addAll(joining.buses());
				joins.put(joining.mix(), staying.mix());
			}
		}
		return Map.copyOf(joins);
	}

	private static @Nullable Mix sharing(List<Mix> mixes, Set<BusKey> buses) {
		return mixes.stream().filter(mix -> mix.buses().stream().anyMatch(buses::contains)).findFirst().orElse(null);
	}

	/**
	 * What to add to the block numbers of a stream to get those of the mix it joins, so that the stream goes on from
	 * what was heard of it.
	 *
	 * @param mixBlock the block of the mix being heard
	 * @param sessionBlock the block of the stream being heard
	 * @return the difference
	 */
	public static long base(long mixBlock, long sessionBlock) {
		return mixBlock - sessionBlock;
	}
}
