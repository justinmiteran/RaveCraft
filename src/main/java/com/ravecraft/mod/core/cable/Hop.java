package com.ravecraft.mod.core.cable;

/**
 * One crossing of a mixer table: the signal enters a voie and leaves by one of the table's outputs.
 *
 * @param voieBlock the block of the voie
 * @param voie the voie inside its block, from 0
 * @param side the socket it enters by: 0 for left, 1 for right
 * @param monoCopy whether the voie copies its left input to both sides, its right socket being empty
 * @param out the output it leaves by
 * @param outBlock the block of that output
 * @param outSlot the Aux inside that block, 0 for the Master
 * @param send the Aux of the table the voie sends to, numbered left to right; -1 for the Master
 */
public record Hop(DevicePos voieBlock, int voie, int side, boolean monoCopy, HopOut out, DevicePos outBlock, int outSlot,
		int send) {
}
