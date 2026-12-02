package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.core.machine.MachineProcess;
import com.ravecraft.mod.core.machine.MachineProcess.TickResult;
import com.ravecraft.mod.menu.MachineMenu;
import com.ravecraft.mod.recipe.MachineEnergy;
import com.ravecraft.mod.recipe.MachineKind;
import com.ravecraft.mod.recipe.MachineRecipe;
import com.ravecraft.mod.recipe.MachineRecipeInput;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The recipe a machine works on and its operations: the recipe is looked up from the contents, {@link MachineProcess}
 * does the timing and the energy, the energy is taken from the energy slot, and the ingredients become the result in
 * the output slot.
 */
final class MachineCrafting {
	private static final String ENERGY_KEY = "energy";
	private static final String CAPACITY_KEY = "energy_capacity";
	private static final String PROGRESS_KEY = "progress";
	private static final String RECIPE_KEY = "recipe";

	private final MachineInventory items;
	private final MachineProcess process = new MachineProcess();
	private @Nullable RecipeHolder<MachineRecipe> recipe;
	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case MachineMenu.DATA_PROGRESS -> process.progress();
				case MachineMenu.DATA_TOTAL -> process.total();
				case MachineMenu.DATA_CAPACITY -> process.capacity();
				case MachineMenu.DATA_RESULT -> resultId();
				default -> process.energy();
			};
		}

		@Override
		public void set(int index, int value) {
			// Read-only: the server is the source of truth.
		}

		@Override
		public int getCount() {
			return MachineMenu.DATA_COUNT;
		}
	};

	MachineCrafting(MachineInventory items) {
		this.items = items;
	}

	/** The values the menu syncs: progress, total, energy, energy capacity and result. */
	ContainerData data() {
		return data;
	}

	int progress() {
		return process.progress();
	}

	int total() {
		return process.total();
	}

	int energy() {
		return process.energy();
	}

	private MachineRecipeInput input(MachineKind kind) {
		return new MachineRecipeInput(List.of(items.get(MachineBlockEntity.INPUT_0),
				items.get(MachineBlockEntity.INPUT_1), items.get(MachineBlockEntity.INPUT_2)),
				kind.needsMold() ? items.get(MachineBlockEntity.MOLD) : ItemStack.EMPTY);
	}

	/**
	 * Looks the recipe up again from the contents.
	 *
	 * @return whether it was looked up: only on the server
	 */
	boolean findRecipe(Level level, MachineKind kind) {
		if (!(level instanceof ServerLevel server)) {
			return false;
		}
		recipe = server.recipeAccess().getRecipeFor(kind.type(), input(kind), server).orElse(null);
		if (recipe == null) {
			process.setRecipe(null, 0);
		} else {
			process.setRecipe(recipe.id(), recipe.value().processingTime());
		}
		return true;
	}

	/**
	 * Runs the process for one tick.
	 *
	 * @param crafted run when an operation changed the contents
	 * @param working run on a tick spent working
	 * @return whether the machine works (and is lit)
	 */
	boolean work(Level level, MachineKind kind, Runnable crafted, Runnable working) {
		TickResult result = process.tick(outputFits(kind), () -> refuel(level));
		if (result == TickResult.DONE && craft(kind)) {
			crafted.run();
		} else if (result == TickResult.WORKING) {
			working.run();
		}
		return result == TickResult.WORKING || result == TickResult.DONE;
	}

	/** The registry id of the current recipe's result, which the menu syncs to colour its arrow. */
	private int resultId() {
		return recipe == null ? MachineMenu.NO_RESULT
				: BuiltInRegistries.ITEM.getId(recipe.value().result().item().value());
	}

	private boolean outputFits(MachineKind kind) {
		if (recipe == null) {
			return false;
		}
		ItemStack result = recipe.value().assemble(input(kind));
		ItemStack output = items.get(MachineBlockEntity.OUTPUT);
		return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
				&& output.getCount() + result.getCount() <= output.getMaxStackSize();
	}

	/** Uses one energy item from the energy slot, if there is one. */
	private int refuel(Level level) {
		ItemStack fuel = items.get(MachineBlockEntity.ENERGY);
		int units = MachineEnergy.operations(level, fuel);
		if (units > 0) {
			fuel.shrink(1);
		}
		return units;
	}

	/**
	 * Consumes each ingredient's count from its slot and adds the result to the output.
	 *
	 * @return whether the contents changed
	 */
	private boolean craft(MachineKind kind) {
		if (recipe == null) {
			return false;
		}
		MachineRecipe current = recipe.value();
		MachineRecipeInput input = input(kind);
		int[] slots = current.assignment(input).orElse(null);
		if (slots == null) {
			return false;
		}
		ItemStack result = current.assemble(input);
		for (int i = 0; i < slots.length; i++) {
			items.get(slots[i]).shrink(current.ingredients().get(i).count());
		}
		ItemStack output = items.get(MachineBlockEntity.OUTPUT);
		if (output.isEmpty()) {
			items.set(MachineBlockEntity.OUTPUT, result);
		} else {
			output.grow(result.getCount());
		}
		return true;
	}

	void save(ValueOutput output) {
		output.putInt(ENERGY_KEY, process.energy());
		output.putInt(CAPACITY_KEY, process.capacity());
		output.putInt(PROGRESS_KEY, process.progress());
		output.storeNullable(RECIPE_KEY, Recipe.KEY_CODEC, recipe == null ? null : recipe.id());
	}

	void load(ValueInput input) {
		ResourceKey<Recipe<?>> saved = input.read(RECIPE_KEY, Recipe.KEY_CODEC).orElse(null);
		process.load(input.getIntOr(ENERGY_KEY, 0), input.getIntOr(CAPACITY_KEY, 0), input.getIntOr(PROGRESS_KEY, 0),
				saved);
	}
}
