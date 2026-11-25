package com.ravecraft.mod.item;

import com.ravecraft.mod.core.cable.Segment;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** A cable between two devices. It takes a dye. */
public class AudioCableItem extends Item {
	private static final int RGB = 0xFFFFFF;

	/**
	 * An audio cable.
	 *
	 * @param properties the item's properties
	 */
	public AudioCableItem(Properties properties) {
		super(properties);
	}

	/**
	 * The colour of a cable.
	 *
	 * @param stack the cable
	 * @return its colour as 0xRRGGBB, or {@link Segment#NO_COLOR} when it was never dyed
	 */
	public static int color(ItemStack stack) {
		DyedItemColor dye = stack.get(DataComponents.DYED_COLOR);
		return dye == null ? Segment.NO_COLOR : dye.rgb() & RGB;
	}
}
