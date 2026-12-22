package com.ravecraft.mod.core.mixer;

/**
 * A strip of a digital mixer table's window.
 *
 * @param kind what it controls
 * @param index which one, across the table, from 0; always 0 for the Master
 */
public record TableStrip(Kind kind, int index) {
	/** The Master's strip. */
	public static final TableStrip MASTER = new TableStrip(Kind.MASTER, 0);

	/** What a strip controls. */
	public enum Kind {
		/** A voie. */
		VOIE,
		/** An Aux. */
		AUX,
		/** A Matrix. */
		MATRIX,
		/** A DCA, which belongs to the table and to no block. */
		DCA,
		/** An effect. */
		EFFECT,
		/** The Master. */
		MASTER
	}

	/**
	 * The strip at a place of the Bus layer: every Aux, then every Matrix.
	 *
	 * @param place the place, from 0
	 * @param auxes the Aux of the table
	 * @return the strip
	 */
	public static TableStrip bus(int place, int auxes) {
		return place < auxes ? new TableStrip(Kind.AUX, place) : new TableStrip(Kind.MATRIX, place - auxes);
	}

	/**
	 * Where this strip is in its layer.
	 *
	 * @param auxes the Aux of the table
	 * @return its place, from 0
	 */
	public int place(int auxes) {
		return kind == Kind.MATRIX ? auxes + index : index;
	}

	/**
	 * The same strip once the table's blocks have changed.
	 *
	 * @param block where its block is now, or a negative number when it is gone
	 * @param perBlock how many strips of its kind a block holds
	 * @param count how many the table holds
	 * @return the strip, or the nearest one when it is gone; a DCA never moves
	 */
	public TableStrip follow(int block, int perBlock, int count) {
		if (kind == Kind.DCA) {
			return this;
		}
		int now = block < 0 ? index : block * perBlock + index % perBlock;
		return new TableStrip(kind, Math.min(now, count - 1));
	}
}
