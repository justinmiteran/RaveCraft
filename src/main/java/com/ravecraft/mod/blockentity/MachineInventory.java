package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.recipe.MachineEnergy;
import com.ravecraft.mod.recipe.MachineKind;
import com.ravecraft.mod.registry.ModTags;
import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The slots of a machine and what each takes: hoppers fill the inputs from the top and the energy from the sides,
 * and empty the output from below; the mold slot is never reached by hoppers.
 */
final class MachineInventory {
	private static final int[] SLOTS_UP = {MachineBlockEntity.INPUT_0, MachineBlockEntity.INPUT_1,
			MachineBlockEntity.INPUT_2};
	private static final int[] SLOTS_SIDE = {MachineBlockEntity.ENERGY};
	private static final int[] SLOTS_DOWN = {MachineBlockEntity.OUTPUT};

	private final NonNullList<ItemStack> items = NonNullList.withSize(MachineBlockEntity.SIZE, ItemStack.EMPTY);

	ItemStack get(int slot) {
		return items.get(slot);
	}

	void set(int slot, ItemStack stack) {
		items.set(slot, stack);
	}

	ItemStack remove(int slot, int count) {
		return ContainerHelper.removeItem(items, slot, count);
	}

	ItemStack removeNoUpdate(int slot) {
		return ContainerHelper.takeItem(items, slot);
	}

	boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	void clear() {
		items.clear();
	}

	void save(ValueOutput output) {
		ContainerHelper.saveAllItems(output, items);
	}

	/** Replaces every slot: only the filled ones are saved, so what they held before must go first. */
	void load(ValueInput input) {
		items.clear();
		ContainerHelper.loadAllItems(input, items);
	}

	/**
	 * Energy slot: the machine energy items only. Mold slot: a mold, on a machine that uses one. Output: nothing.
	 * Inputs: a stack of the same item, or an empty slot when no other input holds that item (so one ingredient does
	 * not spread over the three slots); the inputs the machine does not use take nothing.
	 */
	boolean canPlace(int slot, ItemStack stack, MachineKind kind, @Nullable Level level) {
		return switch (slot) {
			case MachineBlockEntity.ENERGY -> level != null && MachineEnergy.isEnergy(level, stack);
			case MachineBlockEntity.MOLD -> kind.needsMold() && stack.is(ModTags.Items.MOLDS);
			case MachineBlockEntity.OUTPUT -> false;
			default -> fitsInput(slot, stack, kind);
		};
	}

	private boolean fitsInput(int slot, ItemStack stack, MachineKind kind) {
		if (slot >= kind.inputs()) {
			return false;
		}
		ItemStack here = items.get(slot);
		if (!here.isEmpty()) {
			return ItemStack.isSameItemSameComponents(here, stack);
		}
		return Arrays.stream(SLOTS_UP)
				.noneMatch(other -> other != slot && ItemStack.isSameItemSameComponents(items.get(other), stack));
	}

	static int[] slotsForFace(Direction side, MachineKind kind) {
		if (side == Direction.UP) {
			return Arrays.copyOf(SLOTS_UP, kind.inputs());
		}
		return side == Direction.DOWN ? SLOTS_DOWN.clone() : SLOTS_SIDE.clone();
	}

	static boolean canTakeThroughFace(int slot, Direction side) {
		return side == Direction.DOWN && slot == MachineBlockEntity.OUTPUT;
	}
}
