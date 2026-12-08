package com.ravecraft.mod.datagen;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

/** Crafting, cooking, stonecutter and machine recipes: {@link TableRecipes} and {@link ProcessingRecipes}. */
public class RaveCraftRecipeProvider extends FabricRecipeProvider {
	/**
	 * A provider writing to {@code output}.
	 *
	 * @param output the pack the files go to
	 * @param registries the registries, once loaded
	 */
	public RaveCraftRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, BootstrapContext<Recipe<?>> recipes,
			BootstrapContext<Advancement> advancements) {
		return new AllRecipes(recipes, advancements, List.of(new TableRecipes(recipes, advancements),
				new ProcessingRecipes(recipes, advancements)));
	}

	/** Every family of recipes, written to the same pack. */
	private static final class AllRecipes extends RecipeProvider {
		private final List<RecipeProvider> families;

		AllRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements,
				List<RecipeProvider> families) {
			super(recipes, advancements);
			this.families = List.copyOf(families);
		}

		@Override
		public void buildRecipes() {
			families.forEach(RecipeProvider::buildRecipes);
		}
	}
}
