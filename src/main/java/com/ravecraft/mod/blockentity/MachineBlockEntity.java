package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.MachineBlock;
import com.ravecraft.mod.recipe.MachineKind;
import com.ravecraft.mod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The contents and the work of any machine: three input slots, a redstone energy slot, an output slot and a mold
 * slot (used by the extruder only, never reached by hoppers). The recipe is looked up again only after a change of
 * contents ({@link #setChanged()}), never every tick; the work is done by {@link MachineCrafting} and the slots
 * are kept by {@link MachineInventory}. Its menu opens through {@link #menu()}.
 */
public class MachineBlockEntity extends BlockEntity implements WorldlyContainer {
	public static final int INPUT_0 = 0;
	public static final int INPUT_1 = 1;
	public static final int INPUT_2 = 2;
	public static final int ENERGY = 3;
	public static final int OUTPUT = 4;
	public static final int MOLD = 5;
	public static final int SIZE = 6;

	private final MachineInventory items = new MachineInventory();
	private final MachineCrafting crafting = new MachineCrafting(items);
	private boolean dirty = true;

	/**
	 * An empty machine.
	 *
	 * @param pos the block position
	 * @param state the machine block state
	 */
	public MachineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MACHINE, pos, state);
	}

	/**
	 * Advances the machine by one tick: finds the recipe if the contents changed, runs the process, produces the
	 * result and lights the block while it works.
	 *
	 * @param level the level
	 * @param pos the block position
	 * @param state the block state
	 * @param machine the block entity
	 */
	public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
		if (machine.dirty) {
			machine.dirty = !machine.crafting.findRecipe(level, machine.kind());
		}
		boolean lit = machine.crafting.work(level, machine.kind(), machine::setChanged,
				() -> setChanged(level, pos, state));
		if (state.getValue(MachineBlock.LIT) != lit) {
			level.setBlockAndUpdate(pos, state.setValue(MachineBlock.LIT, lit));
		}
	}

	/**
	 * Returns the machine's kind.
	 *
	 * @return the kind of the block this entity belongs to
	 */
	public MachineKind kind() {
		return ((MachineBlock) getBlockState().getBlock()).kind();
	}

	/**
	 * Returns the progress of the current operation.
	 *
	 * @return the elapsed ticks, 0 when idle
	 */
	public int progress() {
		return crafting.progress();
	}

	/**
	 * Returns the duration of the current operation.
	 *
	 * @return the ticks one operation takes, 0 without a recipe
	 */
	public int total() {
		return crafting.total();
	}

	/**
	 * Returns the energy reserve.
	 *
	 * @return the operations left before the next redstone is used
	 */
	public int energy() {
		return crafting.energy();
	}

	/**
	 * Returns the values the menu syncs: progress, total, energy and energy capacity.
	 *
	 * @return the read-only menu data
	 */
	public ContainerData data() {
		return crafting.data();
	}

	/**
	 * Returns what opens the machine's menu.
	 *
	 * @return a provider of the menu of this machine
	 */
	public MenuProvider menu() {
		return new MachineMenuProvider(this);
	}

	/** Marks the contents changed: the recipe is looked up again on the next tick. */
	@Override
	public void setChanged() {
		dirty = true;
		super.setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		items.save(output);
		crafting.save(output);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.load(input);
		crafting.load(input);
		dirty = true;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean isEmpty() {
		return items.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		ItemStack removed = items.remove(slot, count);
		if (!removed.isEmpty()) {
			setChanged();
		}
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return items.removeNoUpdate(slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		items.set(slot, stack);
		stack.limitSize(getMaxStackSize(stack));
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		items.clear();
		setChanged();
	}

	/** What each slot takes: see {@link MachineInventory}. */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return items.canPlace(slot, stack, kind(), level);
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return MachineInventory.slotsForFace(side, kind());
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return MachineInventory.canTakeThroughFace(slot, side);
	}
}
