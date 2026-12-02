package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.MaterialsGameTest.crafted;
import static com.ravecraft.mod.gametest.MaterialsGameTest.name;
import static com.ravecraft.mod.gametest.MaterialsGameTest.recipe;

import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;

/** The smelting, storage block and shale recipes. */
public class MaterialsRecipesGameTest {
	private static final Cook SMELT = new Cook(RecipeType.SMELTING, "smelting", 200);
	private static final Cook BLAST = new Cook(RecipeType.BLASTING, "blasting", 100);

	/** A cooking station: its recipe type, the recipe id word and the expected cooking time. */
	private record Cook(RecipeType<?> type, String kind, int time) {
	}

	@GameTest
	public void storageBlockRecipes(GameTestHelper h) {
		RecipeManager recipes = h.getLevel().getServer().getRecipeManager();
		List<ItemLike> contents = List.of(ModItems.RAW_NEODYMIUM, ModItems.NEODYMIUM_INGOT, ModItems.SILICON);
		List<Block> blocks = ModBlocks.storageBlocks();
		for (int i = 0; i < blocks.size(); i++) {
			Block block = blocks.get(i);
			ItemLike content = contents.get(i);
			crafted(h, recipes, name(block), block, CraftingInput.of(3, 3, copies(content, 9)), 1);
			crafted(h, recipes, name(content) + "_from_" + name(block), content,
					CraftingInput.of(1, 1, copies(block, 1)), 9);
		}
		h.succeed();
	}

	@GameTest
	public void smeltingRecipes(GameTestHelper h) {
		RecipeManager recipes = h.getLevel().getServer().getRecipeManager();
		for (ItemLike input : List.of(ModItems.RAW_NEODYMIUM, ModBlocks.DEEPSLATE_NEODYMIUM_ORE)) {
			cooking(h, recipes, input, ModItems.NEODYMIUM_INGOT, SMELT, 1.0F);
			cooking(h, recipes, input, ModItems.NEODYMIUM_INGOT, BLAST, 1.0F);
		}
		cooking(h, recipes, Items.QUARTZ, ModItems.SILICON, BLAST, 0.5F);
		cooking(h, recipes, ModItems.SILICON, ModItems.SILICON_WAFER, SMELT, 0.5F);
		cooking(h, recipes, ModBlocks.OIL_SHALE, ModItems.BITUMEN, SMELT, 0.1F);
		cooking(h, recipes, ModBlocks.OIL_SHALE, ModItems.BITUMEN, BLAST, 0.1F);
		h.assertTrue(recipe(recipes, "silicon_from_smelting_quartz").isEmpty(), "no smelting for quartz");
		h.assertTrue(recipe(recipes, "silicon_wafer_from_blasting_silicon").isEmpty(), "no blasting for silicon");
		h.succeed();
	}

	@GameTest
	public void shaleRecipes(GameTestHelper h) {
		RecipeManager recipes = h.getLevel().getServer().getRecipeManager();
		crafted(h, recipes, ModBlocks.POLISHED_SHALE, CraftingInput.of(2, 2, copies(ModBlocks.SHALE, 4)), 4);
		crafted(h, recipes, ModBlocks.SHALE_BRICKS, CraftingInput.of(2, 2, copies(ModBlocks.POLISHED_SHALE, 4)), 4);
		crafted(h, recipes, ModBlocks.CHISELED_SHALE, CraftingInput.of(1, 2, copies(ModBlocks.SHALE_BRICK_SLAB, 2)), 1);
		for (Block shape : ModBlocks.shaleFamily()) {
			if (shape instanceof StairBlock || shape instanceof SlabBlock || shape instanceof WallBlock) {
				h.assertTrue(recipe(recipes, name(shape)).isPresent(), shape + " crafting recipe");
			}
		}
		List<Block> family = ModBlocks.shaleFamily();
		stonecut(h, recipes, ModBlocks.SHALE, family.subList(1, family.size()));
		stonecut(h, recipes, ModBlocks.POLISHED_SHALE, family.subList(5, family.size()));
		stonecut(h, recipes, ModBlocks.SHALE_BRICKS, family.subList(9, family.size()));
		h.succeed();
	}

	private static void cooking(GameTestHelper h, RecipeManager recipes, ItemLike input, ItemLike result, Cook cook,
			float xp) {
		String id = name(result) + "_from_" + cook.kind() + "_" + name(input);
		Recipe<?> recipe = recipe(recipes, id).orElseThrow(() -> h.assertionException(id + " missing"));
		h.assertTrue(recipe.getType() == cook.type(), id + " type");
		AbstractCookingRecipe cooking = (AbstractCookingRecipe) recipe;
		h.assertTrue(cooking.assemble(new SingleRecipeInput(new ItemStack(input))).is(result.asItem()), id + " result");
		h.assertValueEqual(cooking.cookingTime(), cook.time(), id + " time");
		h.assertValueEqual(cooking.experience(), xp, id + " xp");
	}

	private static void stonecut(GameTestHelper h, RecipeManager recipes, Block base, List<Block> results) {
		for (Block result : results) {
			String id = name(result) + "_from_" + name(base) + "_stonecutting";
			Recipe<?> recipe = recipe(recipes, id).orElseThrow(() -> h.assertionException(id + " missing"));
			h.assertTrue(recipe.getType() == RecipeType.STONECUTTING, id + " type");
		}
	}

	private static List<ItemStack> copies(ItemLike item, int n) {
		return Collections.nCopies(n, new ItemStack(item));
	}
}
