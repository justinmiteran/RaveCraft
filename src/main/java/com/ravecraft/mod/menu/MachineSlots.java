package com.ravecraft.mod.menu;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.MachineBlockEntity;
import com.ravecraft.mod.core.machine.MachineLayout;
import com.ravecraft.mod.recipe.MachineEnergy;
import com.ravecraft.mod.recipe.MachineKind;
import com.ravecraft.mod.registry.ModTags;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The slots of a {@link MachineMenu} and where a shift-click sends a stack. */
final class MachineSlots {
	private static final int INVENTORY_START = MachineBlockEntity.SIZE;
	private static final int HOTBAR_START = INVENTORY_START + 27;
	private static final int HOTBAR_END = HOTBAR_START + 9;

	private MachineSlots() {
	}

	/** Adds the machine slots: the inputs, the energy, the output and the mold, at the {@link MachineLayout} places. */
	static void addMachineSlots(MachineMenu menu, Container container, MachineKind kind) {
		Level level = menu.level();
		for (int i = MachineBlockEntity.INPUT_0; i <= MachineBlockEntity.INPUT_2; i++) {
			menu.add(new MachineSlot(container, level, i, MachineLayout.inputX(i, kind.inputs()),
					MachineLayout.INPUT_Y, i < kind.inputs()));
		}
		menu.add(new MachineSlot(container, level, MachineBlockEntity.ENERGY, MachineLayout.ENERGY_X, MachineLayout.ENERGY_Y,
				true));
		menu.add(new MachineSlot(container, level, MachineBlockEntity.OUTPUT, MachineLayout.OUTPUT_X, MachineLayout.OUTPUT_Y,
				true));
		menu.add(new MachineSlot(container, level, MachineBlockEntity.MOLD, MachineLayout.MOLD_X, MachineLayout.MOLD_Y,
				kind.needsMold()));
	}

	/**
	 * Shift-click: the output and the machine slots go to the inventory; from the inventory, a mold goes to the mold
	 * slot, redstone to the energy slot (or onto redstone already in an input), anything else to the inputs, and what
	 * does not fit moves between inventory and hotbar.
	 */
	static ItemStack quickMove(MachineMenu menu, Player player, int index) {
		Slot slot = menu.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack clicked = stack.copy();
		if (!moveFrom(menu, index, stack)) {
			return ItemStack.EMPTY;
		}
		if (index == MachineBlockEntity.OUTPUT) {
			slot.onQuickCraft(stack, clicked);
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == clicked.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return clicked;
	}

	/** Moves a shift-clicked stack; returns whether anything moved. */
	private static boolean moveFrom(MachineMenu menu, int index, ItemStack stack) {
		if (index < INVENTORY_START) {
			return menu.move(stack, INVENTORY_START, HOTBAR_END, index == MachineBlockEntity.OUTPUT);
		}
		if (moveIntoMachine(menu, stack)) {
			return true;
		}
		return index < HOTBAR_START
				? menu.move(stack, HOTBAR_START, HOTBAR_END, false)
				: menu.move(stack, INVENTORY_START, HOTBAR_START, false);
	}

	/**
	 * From the inventory: a mold goes to the mold slot only, on a machine that uses one; redstone to the energy
	 * slot (or onto redstone in an input); anything else to the inputs.
	 */
	private static boolean moveIntoMachine(MachineMenu menu, ItemStack stack) {
		if (menu.kind().needsMold() && stack.is(ModTags.Items.MOLDS)) {
			return menu.move(stack, MachineBlockEntity.MOLD, MachineBlockEntity.MOLD + 1, false);
		}
		if (MachineEnergy.isEnergy(menu.level(), stack)) {
			return menu.move(stack, MachineBlockEntity.ENERGY, MachineBlockEntity.ENERGY + 1, false)
					|| mergeIntoInputs(menu, stack);
		}
		return menu.move(stack, MachineBlockEntity.INPUT_0, MachineBlockEntity.INPUT_2 + 1, false);
	}

	/**
	 * Redstone goes to an input only to join redstone already there (a recipe ingredient), never to an empty input:
	 * a full energy slot must not spill fuel into the inputs and jam the recipe.
	 */
	private static boolean mergeIntoInputs(MachineMenu menu, ItemStack stack) {
		boolean moved = false;
		for (Slot input : menu.inputSlots()) {
			if (ItemStack.isSameItemSameComponents(input.getItem(), stack)) {
				moved |= menu.move(stack, input.index, input.index + 1, false);
			}
		}
		return moved;
	}

	/**
	 * A machine slot: the energy slot takes the machine energy items only, the mold slot molds only, the output nothing, the inputs
	 * what the machine takes; the inputs (and the mold slot) the machine does not use are hidden and take nothing.
	 */
	static final class MachineSlot extends Slot {
		/** The vanilla redstone silhouette shown in the empty energy slot. */
		private static final Identifier EMPTY_ENERGY_ICON = Identifier.withDefaultNamespace("container/slot/redstone_dust");
		/** The mold silhouette shown in the empty mold slot. */
		private static final Identifier EMPTY_MOLD_ICON = RaveCraft.id("container/slot/mold");

		private final Level level;
		private final boolean active;

		MachineSlot(Container container, Level level, int slot, int x, int y, boolean active) {
			super(container, slot, x, y);
			this.level = level;
			this.active = active;
		}

		@Override
		public @Nullable Identifier getNoItemIcon() {
			return switch (getContainerSlot()) {
				case MachineBlockEntity.ENERGY -> EMPTY_ENERGY_ICON;
				case MachineBlockEntity.MOLD -> EMPTY_MOLD_ICON;
				default -> null;
			};
		}

		@Override
		public boolean isActive() {
			return active;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			if (!active) {
				return false;
			}
			return switch (getContainerSlot()) {
				case MachineBlockEntity.ENERGY -> MachineEnergy.isEnergy(level, stack);
				case MachineBlockEntity.MOLD -> stack.is(ModTags.Items.MOLDS);
				case MachineBlockEntity.OUTPUT -> false;
				default -> container.canPlaceItem(getContainerSlot(), stack);
			};
		}

		/** An empty slot can be modified too: vanilla asks whether nothing may be placed, which the rules above refuse. */
		@Override
		public boolean allowModification(Player player) {
			return active && !hasItem() ? mayPickup(player) : super.allowModification(player);
		}
	}
}
