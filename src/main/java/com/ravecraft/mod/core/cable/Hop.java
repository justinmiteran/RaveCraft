package com.ravecraft.mod.core.cable;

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
 * @param table the blocks of the table, left to right, the Master last, for a Matrix; empty otherwise
 */
public record Hop(DevicePos voieBlock, int voie, int side, boolean monoCopy, HopOut out, DevicePos outBlock, int outSlot,
		int send, List<DevicePos> table) {
	private static final int AUXES = MixerModel.DIGITAL.auxes();

	/** Copies the table. */
	public Hop {
		table = List.copyOf(table);
	}

	/**
	 * A crossing to the Master or to an Aux.
	 *
	 * @param voieBlock the block of the voie
	 * @param voie the voie inside its block, from 0
	 * @param side the socket it enters by: 0 for left, 1 for right
	 * @param monoCopy whether the voie copies its left input to both sides
	 * @param out the output it leaves by
	 * @param outBlock the block of that output
	 * @param outSlot the Aux inside that block, 0 for the Master
	 * @param send the Aux of the table the voie sends to; -1 for the Master
	 */
	public Hop(DevicePos voieBlock, int voie, int side, boolean monoCopy, HopOut out, DevicePos outBlock, int outSlot,
			int send) {
		this(voieBlock, voie, side, monoCopy, out, outBlock, outSlot, send, List.of());
	}

	/**
	 * The crossings a signal takes inside the table to reach this output: for a Matrix, the ones to the outputs it mixes,
	 * as a speaker on them has them.
	 *
	 * @return the crossings to the Master side it carries, if the voie feeds it, and to every Aux; else this one alone
	 */
	public List<Hop> taps() {
		if (!out.isMatrix()) {
			return List.of(this);
		}
		List<Hop> taps = new ArrayList<>();
		int wanted = out == HopOut.MATRIX_L ? 0 : 1;
		if (monoCopy || side == wanted) {
			taps.add(to(wanted == 0 ? HopOut.MASTER_L : HopOut.MASTER_R, table.getLast(), 0, -1));
		}
		for (int aux = 0; aux < table.size() * AUXES; aux++) {
			taps.add(to(HopOut.AUX, table.get(aux / AUXES), aux % AUXES, aux));
		}
		return List.copyOf(taps);
	}

	private Hop to(HopOut output, DevicePos block, int slot, int aux) {
		return new Hop(voieBlock, voie, side, monoCopy, output, block, slot, aux);
	}
}
