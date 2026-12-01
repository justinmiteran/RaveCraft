package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/** Gives a cable back as an item. */
public final class CableDrops {
	private CableDrops() {
	}

	/**
	 * One cable as an item.
	 *
	 * @param color its colour as 0xRRGGBB, or {@link Segment#NO_COLOR}
	 * @return the item
	 */
	public static ItemStack stack(int color) {
		ItemStack stack = new ItemStack(ModItems.AUDIO_CABLE);
		if (color != Segment.NO_COLOR) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
		}
		return stack;
	}

	/** Drops one cable at the centre of {@code pos}. */
	static void spawn(ServerLevel level, BlockPos pos, int color) {
		Vec3 centre = Vec3.atCenterOf(pos);
		ItemEntity item = new ItemEntity(level, centre.x, centre.y, centre.z, stack(color));
		item.setDefaultPickUpDelay();
		level.addFreshEntity(item);
	}
}
