package com.ravecraft.mod.core.speaker;

/** How line array modules make a column: what they hang from and how many there may be. */
public final class ColumnRules {
	/** The most modules a column holds. */
	public static final int MAX_MODULES = 16;

	private ColumnRules() {
	}

	/** What is above a hanging module. */
	public enum Hang {
		/** A bumper. */
		BUMPER,
		/** Another module. */
		MODULE,
		/** Anything else. */
		NONE
	}

	/**
	 * A column of modules, as found by walking its blocks.
	 *
	 * @param size the number of modules
	 * @param headIndex the place, counted from the top, of the module that has the sockets
	 * @param anchored whether the column hangs from a bumper or stands on a festival sub
	 */
	public record Column(int size, int headIndex, boolean anchored) {
		/**
		 * Whether the column lost what holds its head, so that it stays silent.
		 *
		 * @return true when it is not anchored
		 */
		public boolean cut() {
			return !anchored;
		}
	}

	/**
	 * Whether a module may hang under what is above it.
	 *
	 * @param above what is above
	 * @return true under a bumper or a module
	 */
	public static boolean mayHang(Hang above) {
		return above != Hang.NONE;
	}

	/**
	 * Whether a column takes one module more.
	 *
	 * @param modulesNow the modules it has
	 * @return true below {@link #MAX_MODULES}
	 */
	public static boolean fits(int modulesNow) {
		return modulesNow < MAX_MODULES;
	}
}
