package com.ravecraft.mod.client.compat.jei;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.recipe.CableDyeRecipe;
import com.ravecraft.mod.registry.ModItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** The JEI pages of the cable dyeing recipe: eight cables and one dye, for each dye. */
final class CableDyeDisplays {
	private static final Recipe.CommonInfo COMMON = new Recipe.CommonInfo(false);
	private static final CraftingRecipe.CraftingBookInfo BOOK =
			new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, "");

	private CableDyeDisplays() {
	}

	/** One page per dye. */
	static List<RecipeHolder<CraftingRecipe>> pages() {
		return Arrays.stream(DyeColor.values()).map(CableDyeDisplays::page).toList();
	}

	private static RecipeHolder<CraftingRecipe> page(DyeColor dye) {
		List<Ingredient> ingredients = new ArrayList<>(
				Collections.nCopies(CableDyeRecipe.MAX_CABLES, Ingredient.of(ModItems.AUDIO_CABLE)));
		ingredients.add(Ingredient.of(Items.DYE.pick(dye)));
		ItemStack dyed = CableDyeRecipe.dyed(new ItemStack(ModItems.AUDIO_CABLE), CableDyeRecipe.MAX_CABLES, List.of(dye));
		return new RecipeHolder<>(
				ResourceKey.create(Registries.RECIPE, RaveCraft.id("jei/cable_dye/" + dye.getSerializedName())),
				new ShapelessRecipe(COMMON, BOOK, ItemStackTemplate.fromNonEmptyStack(dyed), ingredients));
	}
}
