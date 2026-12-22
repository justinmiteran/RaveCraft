package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.mix.PflEntries;
import java.util.HashSet;
import java.util.Set;

/** The voies the player listens to in the headphones (PFL), on this client only. Written on the client thread. */
public final class PflSelection {
	private volatile Set<PflEntries.Voie> voies = Set.of();

	/**
	 * The voies listened to.
	 *
	 * @return an immutable copy
	 */
	public Set<PflEntries.Voie> voies() {
		return voies;
	}

	/**
	 * Listens to {@code voie}, or stops listening to it.
	 *
	 * @param voie the voie
	 */
	public void toggle(PflEntries.Voie voie) {
		Set<PflEntries.Voie> next = new HashSet<>(voies);
		if (!next.remove(voie)) {
			next.add(voie);
		}
		voies = Set.copyOf(next);
	}

	/**
	 * Whether {@code voie} is listened to.
	 *
	 * @param voie the voie
	 * @return whether it is selected
	 */
	public boolean has(PflEntries.Voie voie) {
		return voies.contains(voie);
	}

	/** Listens to nothing. */
	public void clear() {
		voies = Set.of();
	}
}
