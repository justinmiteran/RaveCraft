package com.ravecraft.mod.world.speaker;

import net.minecraft.core.Direction;

/** A block that holds a line array column: the bumper above a hanging one, the festival sub under a standing one. */
public interface ColumnAnchor {
	/**
	 * Whether this block holds a column of modules on one of its sides.
	 *
	 * @param modules the side the modules are on
	 * @return true when a column there is held by this block
	 */
	boolean anchors(Direction modules);
}
