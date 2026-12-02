package com.ravecraft.mod.datagen;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;

/**
 * Table crafts written from keys: each key is what a slot accepts and the criterion that unlocks the recipe.
 * Ingredients that other mods also make are asked for by convention tag ({@code c:}), so their iron or copper works.
 */
abstract class KeyedRecipes extends RecipeProvider {
	KeyedRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
		super(recipes, advancements);
	}

	/**
	 * A shaped craft: each symbol stands for the key at the same index, and each key unlocks it (spec 6.2).
	 *
	 * @param category the recipe book tab
	 * @param result what it makes, one at a time
	 * @param symbols one symbol per key
	 * @param keys the keys
	 * @param rows the pattern
	 */
	protected void shapedCraft(RecipeCategory category, ItemLike result, String symbols, Key[] keys,
			String... rows) {
		shapedCraft(category, result, 1, symbols, keys, rows);
	}

	/**
	 * A shaped craft that makes {@code count} at once.
	 *
	 * @param category the recipe book tab
	 * @param result what it makes
	 * @param count how many it makes
	 * @param symbols one symbol per key
	 * @param keys the keys
	 * @param rows the pattern
	 */
	protected void shapedCraft(RecipeCategory category, ItemLike result, int count, String symbols, Key[] keys,
			String... rows) {
		ShapedRecipeBuilder builder = shaped(category, result, count);
		for (int i = 0; i < keys.length; i++) {
			builder.define(symbols.charAt(i), keys[i].ingredient());
		}
		for (String row : rows) {
			builder.pattern(row);
		}
		for (Key key : keys) {
			builder.unlockedBy(key.criterionName(), key.criterion());
		}
		builder.save(output);
	}

	/**
	 * A shapeless craft: a repeated key counts twice, and each distinct key unlocks it (spec 6.2).
	 *
	 * @param result what it makes
	 * @param count how many it makes
	 * @param keys the ingredients
	 */
	protected void shapelessCraft(ItemLike result, int count, Key... keys) {
		ShapelessRecipeBuilder builder = shapeless(RecipeCategory.MISC, result, count);
		Set<String> seen = new HashSet<>();
		for (Key key : keys) {
			builder.requires(key.ingredient());
			if (seen.add(key.criterionName())) {
				builder.unlockedBy(key.criterionName(), key.criterion());
			}
		}
		builder.save(output);
	}

	/**
	 * Any iron ingot.
	 *
	 * @return the key
	 */
	protected Key iron() {
		return key(ConventionalItemTags.IRON_INGOTS, Items.IRON_INGOT);
	}

	/**
	 * Any copper ingot.
	 *
	 * @return the key
	 */
	protected Key copper() {
		return key(ConventionalItemTags.COPPER_INGOTS, Items.COPPER_INGOT);
	}

	/**
	 * Any redstone dust.
	 *
	 * @return the key
	 */
	protected Key redstone() {
		return key(ConventionalItemTags.REDSTONE_DUSTS, Items.REDSTONE);
	}

	/**
	 * A key asking for anything in {@code tag}; its criterion is named after the vanilla {@code named} item.
	 *
	 * @param tag what it accepts
	 * @param named the item that names its criterion
	 * @return the key
	 */
	protected Key key(TagKey<Item> tag, ItemLike named) {
		return new Key(tag(tag), getHasName(named), has(tag));
	}

	/**
	 * A key asking for exactly {@code item}.
	 *
	 * @param item what it accepts
	 * @return the key
	 */
	protected Key key(ItemLike item) {
		return new Key(Ingredient.of(item), getHasName(item), has(item));
	}

	/**
	 * A crafting key: what it accepts, and the criterion that unlocks the recipe.
	 *
	 * @param ingredient what the slot accepts
	 * @param criterionName the name of the unlocking criterion
	 * @param criterion the unlocking criterion
	 */
	protected record Key(Ingredient ingredient, String criterionName, Criterion<?> criterion) {
	}
}
