package com.ravecraft.mod.blockentity;

import net.minecraft.world.item.component.DyedItemColor;
import org.jspecify.annotations.Nullable;

/** A block entity whose fabric or grille takes a dye. */
public interface FabricTinted {
	/**
	 * RGB colour of the fabric, as tinted by the client.
	 *
	 * @return the fabric's RGB colour
	 */
	int fabricColor();

	/**
	 * The dye on the fabric, or null when undyed.
	 *
	 * @return the dye, or null
	 */
	@Nullable DyedItemColor dyedColor();
}
