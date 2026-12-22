package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/** Cables as items: their colour, and how they are given back. */
public final class CableDrops {
	private static final int RGB = 0xFFFFFF;

	private CableDrops() {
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

	/**
	 * One cable as an item.
	 *
	 * @param color its colour as 0xRRGGBB, or {@link Segment#NO_COLOR}
	 * @return the item
	 */
	public static ItemStack stack(int color) {
		return stack(color, 1);
	}

	/**
	 * Some cables as one stack.
	 *
	 * @param color their colour as 0xRRGGBB, or {@link Segment#NO_COLOR}
	 * @param count how many
	 * @return the stack
	 */
	public static ItemStack stack(int color, int count) {
		ItemStack stack = new ItemStack(ModItems.AUDIO_CABLE, count);
		if (color != Segment.NO_COLOR) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
		}
		return stack;
	}

	/** Drops {@code count} cables at the centre of {@code pos}. */
	static void spawn(ServerLevel level, BlockPos pos, int color, int count) {
		Vec3 centre = Vec3.atCenterOf(pos);
		ItemEntity item = new ItemEntity(level, centre.x, centre.y, centre.z, stack(color, count));
		item.setDefaultPickUpDelay();
		level.addFreshEntity(item);
	}
}
