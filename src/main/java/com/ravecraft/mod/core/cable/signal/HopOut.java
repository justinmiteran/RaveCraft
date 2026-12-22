package com.ravecraft.mod.core.cable.signal;

/** Where a signal leaves a mixer table after crossing one of its voies. */
public enum HopOut {
	/** The Master's left output. */
	MASTER_L,
	/** The Master's right output. */
	MASTER_R,
	/** An Aux output. */
	AUX,
	/** The left output of a Matrix, a mix of the other outputs of its table. */
	MATRIX_L,
	/** The right output of a Matrix. */
	MATRIX_R;

	/**
	 * Whether it is a side of a Matrix.
	 *
	 * @return true for a Matrix
	 */
	public boolean isMatrix() {
		return this == MATRIX_L || this == MATRIX_R;
	}
}
