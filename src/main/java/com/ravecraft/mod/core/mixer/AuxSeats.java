package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.cable.DevicePos;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Keeps each send of a voie on the same Aux when its table changes. A send is numbered by the place of the Aux's block
 * in the table, so a block joining on the left, or a table split, renumbers the Aux: the sends follow their block.
 */
public final class AuxSeats {
	private AuxSeats() {
	}

	/**
	 * Where a block sat when its sends were last numbered.
	 *
	 * @param master the Master block of its table
	 * @param index its place in the table, from the left, from 0
	 */
	public record Seat(DevicePos master, int index) {
	}

	/**
	 * The sends of a voie renumbered after its table changed.
	 *
	 * @param sends the sends, numbered by the old seats
	 * @param voieSeat the old seat of the voie's block: its sends point into that table
	 * @param newIndex the new place of each block of the table, by its old seat; a block not there has gone
	 * @param auxesPerBlock the Aux of each block
	 * @return the sends renumbered, {@link VoieSettings#MAX_SENDS} long; those to a block gone are off
	 */
	public static List<Integer> remap(List<Integer> sends, Seat voieSeat, Map<Seat, Integer> newIndex,
			int auxesPerBlock) {
		List<Integer> out = new ArrayList<>(Collections.nCopies(VoieSettings.MAX_SENDS, DbStep.OFF));
		for (int j = 0; j < sends.size(); j++) {
			Integer block = newIndex.get(new Seat(voieSeat.master(), j / auxesPerBlock));
			int to = block == null ? -1 : block * auxesPerBlock + j % auxesPerBlock;
			if (to >= 0 && to < out.size() && sends.get(j) != DbStep.OFF) {
				out.set(to, sends.get(j));
			}
		}
		return List.copyOf(out);
	}
}
