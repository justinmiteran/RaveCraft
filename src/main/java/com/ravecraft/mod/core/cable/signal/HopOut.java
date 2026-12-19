package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketRole;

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
	 * The way out of a table by a mixer output.
	 *
	 * @param role the role of the output socket
	 * @return its way out
	 * @throws IllegalArgumentException when the socket is no mixer output
	 */
	public static HopOut of(SocketRole role) {
		return switch (role.port()) {
			case MASTER_OUT -> role.side() == Side.RIGHT ? MASTER_R : MASTER_L;
			case MATRIX_OUT -> role.side() == Side.RIGHT ? MATRIX_R : MATRIX_L;
			case AUX_OUT -> AUX;
			default -> throw new IllegalArgumentException("Not a mixer output: " + role);
		};
	}

	/**
	 * Whether it is a side of a Matrix.
	 *
	 * @return true for a Matrix
	 */
	public boolean isMatrix() {
		return this == MATRIX_L || this == MATRIX_R;
	}
}
