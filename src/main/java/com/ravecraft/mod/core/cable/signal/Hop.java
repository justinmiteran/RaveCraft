package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.ArrayList;
import java.util.List;

/**
 * One crossing of a mixer table: the signal enters a voie and leaves by one of the table's outputs.
 *
 * @param voieBlock the block of the voie
 * @param voie the voie inside its block, from 0
 * @param side the socket it enters by: 0 for left, 1 for right
 * @param monoCopy whether the voie copies its left input to both sides, its right socket being empty
 * @param out the output it leaves by
 * @param outBlock the block of that output
 * @param outSlot the Aux or the Matrix inside that block, 0 for the Master
 * @param send the Aux of the table the voie sends to, numbered left to right; -1 for the Master and a Matrix
 * @param table the blocks of the table, left to right, the Master last; may be empty but for a Matrix
 */
public record Hop(DevicePos voieBlock, int voie, int side, boolean monoCopy, HopOut out, DevicePos outBlock, int outSlot,
		int send, List<DevicePos> table) {
	private static final int AUXES = MixerModel.DIGITAL.auxes();

	/** Copies the table. */
	public Hop {
		table = List.copyOf(table);
	}

	/**
	 * This crossing without its table, unless it needs it to be heard: two equal ones sound the same, whatever blocks
	 * the table has.
	 *
	 * @return the crossing, with its table for a Matrix only
	 */
	public Hop bare() {
		return out.isMatrix() || table.isEmpty() ? this : to(out, outBlock, outSlot, send);
	}

	/**
	 * The crossings a signal takes inside the table to reach this output: for a Matrix, the ones to the outputs it mixes,
	 * as a speaker on them has them.
	 *
	 * @return the crossings to the Master side it carries, if the voie feeds it, and to every Aux; else this one alone; all {@link #bare}
	 */
	public List<Hop> taps() {
		if (!out.isMatrix()) {
			return List.of(bare());
		}
		List<Hop> taps = new ArrayList<>();
		int wanted = out == HopOut.MATRIX_L ? 0 : 1;
		if (monoCopy || side == wanted) {
			taps.add(to(wanted == 0 ? HopOut.MASTER_L : HopOut.MASTER_R, table.getLast(), 0, -1));
		}
		// shortcut: the Aux a Matrix has off are rendered too; skip them if the CPU cost shows
		for (int aux = 0; aux < table.size() * AUXES; aux++) {
			taps.add(to(HopOut.AUX, table.get(aux / AUXES), aux % AUXES, aux));
		}
		return List.copyOf(taps);
	}

	private Hop to(HopOut output, DevicePos block, int slot, int aux) {
		return new Hop(voieBlock, voie, side, monoCopy, output, block, slot, aux, List.of());
	}
}
