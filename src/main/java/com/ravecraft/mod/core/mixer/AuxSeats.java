package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Keeps each level on the same Aux or effect when its table changes. A level is numbered by the place of that Aux's or
 * effect's block in the table, so a block joining on the left, or a table split, renumbers them: the levels follow
 * their block.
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
	 * The settings of a block whose table changed: what its voies, Aux and Matrices take from an Aux or an effect follows
	 * it.
	 *
	 * @param settings the settings of the block
	 * @param from its old seat
	 * @param newIndex the new place of each block of the table, by its old seat; a block not there has gone
	 * @param model the model of the table
	 * @return the new settings
	 */
	public static MixerSettings reseat(MixerSettings settings, Seat from, Map<Seat, Integer> newIndex, MixerModel model) {
		UnaryOperator<List<Integer>> auxes = levels -> remap(levels, from, newIndex, model.auxes());
		UnaryOperator<List<Integer>> effects = model.effects() == 0 ? levels -> levels
				: levels -> remap(levels, from, newIndex, model.effects());
		return new MixerSettings(settings.voies().stream().map(voie -> voie.withSends(auxes.apply(voie.sends()))
				.withEffects(effects.apply(voie.effectDb()))).toList(),
				settings.auxes().stream().map(aux -> aux.withEffects(effects.apply(aux.effectDb()))).toList(),
				settings.matrices().stream().map(matrix -> matrix.withAuxes(auxes.apply(matrix.auxDb()))).toList(),
				settings.master(), settings.effects());
	}

	/**
	 * Levels renumbered after their table changed.
	 *
	 * @param levels one per Aux or effect of the table, numbered by the old seats
	 * @param from the old seat of the block that keeps them: they point into that table
	 * @param newIndex the new place of each block of the table, by its old seat; a block not there has gone
	 * @param perBlock the Aux, or the effects, of each block
	 * @return as many levels, renumbered; those of a block gone are off
	 */
	public static List<Integer> remap(List<Integer> levels, Seat from, Map<Seat, Integer> newIndex,
			int perBlock) {
		List<Integer> out = new ArrayList<>(Collections.nCopies(levels.size(), DbStep.OFF));
		for (int j = 0; j < levels.size(); j++) {
			Integer block = newIndex.get(new Seat(from.master(), j / perBlock));
			int to = block == null ? -1 : block * perBlock + j % perBlock;
			if (to >= 0 && to < out.size() && levels.get(j) != DbStep.OFF) {
				out.set(to, levels.get(j));
			}
		}
		return List.copyOf(out);
	}
}
