package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.mix.MixMembers;
import com.ravecraft.mod.core.audio.mix.MixSignal;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The mixes of the attached sessions: each session starts in its own, and those that meet on a table output merge into
 * one. Merged sessions never split. Audio thread only.
 */
final class MixRoster {
	private final TableSettings settings;
	private final List<RenderMix> mixes = new ArrayList<>();
	private int made;

	/** No mix yet; the tables of the next ones read {@code settings} and feed their meters. */
	MixRoster(TableSettings settings) {
		this.settings = settings;
	}

	/**
	 * The mixes.
	 *
	 * @return the mixes, live
	 */
	List<RenderMix> mixes() {
		return mixes;
	}

	/**
	 * Each step, before the sources of ended sessions are taken back: follows the sessions that came and went and the
	 * cables that changed.
	 *
	 * @param attached the attached sessions; those that ended leave it
	 * @param pool the sources
	 * @param now the time, in milliseconds
	 */
	void step(Map<Integer, RenderSession> attached, SourcePool pool, long now) {
		attached.values().removeIf(session -> !session.alive.getAsBoolean());
		for (RenderMix mix : mixes) {
			mix.sessions.keep(attached);
		}
		mixes.removeIf(mix -> mix.sessions.all().isEmpty());
		for (RenderSession session : attached.values()) {
			if (mixes.stream().noneMatch(mix -> mix.sessions.session(session.sessionId) != null)) {
				RenderMix mix = new RenderMix(made++, settings, now);
				mix.open(session);
				mixes.add(mix);
			}
		}
		// Every mix is asked: a change is only seen when it is.
		if (!mixes.stream().filter(mix -> mix.sessions.changed()).toList().isEmpty()) {
			merge();
			mixes.stream().filter(mix -> mix.sessions.changed()).forEach(mix -> MixWiring.wire(mix, pool, now));
		}
	}

	/** Merges the mixes that cross the same table output. */
	private void merge() {
		Map<Integer, Integer> joins = MixMembers.merges(mixes.stream()
				.map(mix -> new MixMembers.Mix(mix.number, mix.firstSounding() != null, MixSignal.buses(paths(mix)))).toList());
		joins.forEach((going, staying) -> numbered(staying).join(numbered(going)));
		mixes.removeIf(mix -> joins.containsKey(mix.number));
	}

	private RenderMix numbered(int number) {
		return mixes.stream().filter(mix -> mix.number == number).findFirst().orElseThrow();
	}

	private static List<RoutedPath> paths(RenderMix mix) {
		return mix.sessions.all().stream().filter(session -> session.here)
				.flatMap(session -> session.outputs().stream()).flatMap(output -> output.paths().stream()).toList();
	}
}
