package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player listening to some voies (PFL) hears in the headphones: each selected voie's signal before its fader,
 * once, however many paths cross it. Found from the paths of the speakers of a session.
 */
public final class PflEntries {
	private PflEntries() {
	}

	/**
	 * A voie a player listens to.
	 *
	 * @param block its mixer block
	 * @param voie its place in the block, from 0
	 */
	public record Voie(DevicePos block, int voie) {
	}

	/** Which ear a signal goes to. */
	public enum Ear {
		/** The left ear: the voie's left input. */
		LEFT,
		/** The right ear: the voie's right input. */
		RIGHT,
		/** Both: a mono voie. */
		BOTH
	}

	/**
	 * One signal to play in the headphones.
	 *
	 * @param start the stream's channel the signal starts from
	 * @param before the tables crossed fully before the voie
	 * @param at the crossing of the voie, of which only its filters apply
	 * @param ear where it goes
	 */
	public record Entry(OutputChannel start, List<Hop> before, Hop at, Ear ear) {
		/** Copies the hops. */
		public Entry {
			before = List.copyOf(before);
		}
	}

	/**
	 * The signals to play for the selected voies.
	 *
	 * @param paths the paths of a session's speakers
	 * @param selected the voies listened to
	 * @return one entry per distinct signal, in the paths' order; none when nothing is selected
	 */
	public static List<Entry> of(List<RoutedPath> paths, Set<Voie> selected) {
		Map<Key, Entry> entries = new LinkedHashMap<>();
		for (RoutedPath path : paths) {
			List<Hop> hops = path.hops();
			for (int i = 0; i < hops.size(); i++) {
				Hop hop = hops.get(i);
				if (selected.contains(new Voie(hop.voieBlock(), hop.voie()))) {
					List<Hop> before = hops.subList(0, i);
					entries.putIfAbsent(new Key(path.start(), before, hop.voieBlock(), hop.voie(), hop.side(),
							hop.monoCopy()), new Entry(path.start(), before, hop, ear(hop)));
				}
			}
		}
		return List.copyOf(entries.values());
	}

	private static Ear ear(Hop hop) {
		if (hop.monoCopy()) {
			return Ear.BOTH;
		}
		return hop.side() == 0 ? Ear.LEFT : Ear.RIGHT;
	}

	/** What makes two crossings of a voie the same signal. */
	private record Key(OutputChannel start, List<Hop> before, DevicePos block, int voie, int side, boolean mono) {
	}
}
