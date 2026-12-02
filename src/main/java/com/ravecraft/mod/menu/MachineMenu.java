package com.ravecraft.mod.menu;

import com.ravecraft.mod.block.MachineBlock;
import com.ravecraft.mod.blockentity.MachineBlockEntity;
import com.ravecraft.mod.recipe.MachineKind;
import com.ravecraft.mod.recipe.MachineRecipe;
import com.ravecraft.mod.registry.ModMenus;
import com.ravecraft.mod.registry.ModRecipes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * The menu of any machine: three inputs, the redstone energy slot, the output and the mold slot, above the player's
 * inventory. It
 * syncs the progress, the energy and the item being made through a {@link ContainerData} and uses the furnace recipe book, whose
 * placement is done by {@link MachineRecipePlacer}. The slot positions are those of
 * {@link MachineLayout}.
 */
public class MachineMenu extends RecipeBookMenu {
	public static final int DATA_PROGRESS = 0;
	public static final int DATA_TOTAL = 1;
	public static final int DATA_ENERGY = 2;
	/** The units of the last energy item, which a full bolt stands for. */
	public static final int DATA_CAPACITY = 3;
	/** The registry id of the item being made, or {@link #NO_RESULT}; it gives the arrow its colour. */
	public static final int DATA_RESULT = 4;
	public static final int DATA_COUNT = 5;
	/** {@link #DATA_RESULT} while the machine has no recipe. */
	public static final int NO_RESULT = -1;
	public static final int INVENTORY_X = 8;
	public static final int INVENTORY_Y = 84;

	private final Container container;
	private final ContainerData data;
	private final MachineKind kind;
	private final Level level;

	/**
	 * The client-side menu, opened from the position the server sends.
	 *
	 * @param id the container id
	 * @param inventory the player's inventory
	 * @param pos the machine's position, which gives its kind
	 */
	public MachineMenu(int id, Inventory inventory, BlockPos pos) {
		this(id, inventory, new SimpleContainer(MachineBlockEntity.SIZE), new SimpleContainerData(DATA_COUNT),
				kindAt(inventory, pos));
	}

	/**
	 * The server-side menu of a machine.
	 *
	 * @param id the container id
	 * @param inventory the player's inventory
	 * @param machine the machine
	 */
	public MachineMenu(int id, Inventory inventory, MachineBlockEntity machine) {
		this(id, inventory, machine, machine.data(), machine.kind());
	}

	/** Adds the machine slots, the player's inventory and the synced data. */
	private MachineMenu(int id, Inventory inventory, Container container, ContainerData data, MachineKind kind) {
		super(ModMenus.MACHINE, id);
		checkContainerSize(container, MachineBlockEntity.SIZE);
		checkContainerDataCount(data, DATA_COUNT);
		this.container = container;
		this.data = data;
		this.kind = kind;
		this.level = inventory.player.level();
		MachineSlots.addMachineSlots(this, container, kind);
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
		addDataSlots(data);
	}

	private static MachineKind kindAt(Inventory inventory, BlockPos pos) {
		return inventory.player.level().getBlockState(pos).getBlock() instanceof MachineBlock machine
				? machine.kind()
				: ModRecipes.WINDING;
	}

	/**
	 * Returns the machine's kind.
	 *
	 * @return the kind, which gives the recipe book tab
	 */
	public MachineKind kind() {
		return kind;
	}

	/**
	 * Returns the progress of the current operation.
	 *
	 * @return a fraction between 0 and 1
	 */
	public float progress() {
		int total = data.get(DATA_TOTAL);
		return total <= 0 ? 0 : Math.clamp((float) data.get(DATA_PROGRESS) / total, 0, 1);
	}

	/**
	 * Returns the energy reserve.
	 *
	 * @return a fraction of the largest reserve, between 0 and 1
	 */
	public float energy() {
		int capacity = data.get(DATA_CAPACITY);
		return capacity <= 0 ? 0 : Math.clamp((float) data.get(DATA_ENERGY) / capacity, 0, 1);
	}

	/**
	 * Returns the item the machine is making.
	 *
	 * @return the result of the current recipe, empty without one
	 */
	public Optional<Item> result() {
		int id = data.get(DATA_RESULT);
		return id == NO_RESULT ? Optional.empty() : Optional.of(BuiltInRegistries.ITEM.byId(id));
	}

	/**
	 * Returns the input slots the machine uses, in order.
	 *
	 * @return the used input slots
	 */
	public List<Slot> inputSlots() {
		return slots.subList(MachineBlockEntity.INPUT_0, MachineBlockEntity.INPUT_0 + kind.inputs());
	}

	/**
	 * Returns the mold slot, shown and used only when the machine needs a mold.
	 *
	 * @return the mold slot
	 */
	public Slot moldSlot() {
		return slots.get(MachineBlockEntity.MOLD);
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	/** Shift-click: see {@link MachineSlots#quickMove}. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return MachineSlots.quickMove(this, player, index);
	}

	/** {@link #moveItemStackTo}, for {@link MachineSlots}. */
	boolean move(ItemStack stack, int from, int to, boolean reverse) {
		return moveItemStackTo(stack, from, to, reverse);
	}

	/** {@link #addSlot}, for {@link MachineSlots}. */
	void add(Slot slot) {
		addSlot(slot);
	}

	/** The level of the player who opened the menu. */
	Level level() {
		return level;
	}

	@Override
	public PostPlaceAction handlePlacement(boolean useMaxItems, boolean allowDroppingItemsToClear,
			RecipeHolder<?> recipe, ServerLevel level, Inventory inventory) {
		if (recipe.value() instanceof MachineRecipe machineRecipe && machineRecipe.kind() == kind) {
			return MachineRecipePlacer.place(this, machineRecipe, useMaxItems, inventory);
		}
		return PostPlaceAction.NOTHING;
	}

	@Override
	public void fillCraftSlotsStackedContents(StackedItemContents contents) {
		for (Slot slot : inputSlots()) {
			contents.accountStack(slot.getItem());
		}
		if (kind.needsMold()) {
			contents.accountStack(moldSlot().getItem());
		}
	}

	@Override
	public RecipeBookType getRecipeBookType() {
		return MachineBookType.MACHINE;
	}
}
