package com.ravecraft.mod.gametest;

import com.ravecraft.mod.registry.ModItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/** Dyeing a cable like the speakers and the grille: one cable and one or more dyes. */
public class CableDyeGameTest {
	private static final int CELLS = 9;
	private static final int SIDE = 3;

	private static ItemStack dye(DyeColor color) {
		return new ItemStack(Items.DYE.pick(color));
	}

	private static DyedItemColor color(DyedItemColor before, DyeColor... dyes) {
		return DyedItemColor.applyDyes(before, List.of(dyes));
	}

	private static ItemStack cable(DyeColor... dyes) {
		ItemStack stack = new ItemStack(ModItems.AUDIO_CABLE);
		if (dyes.length > 0) {
			stack.set(DataComponents.DYED_COLOR, color(null, dyes));
		}
		return stack;
	}

	/** A full grid with {@code stacks} in its last cells. */
	private static CraftingInput grid(ItemStack... stacks) {
		List<ItemStack> cells = new ArrayList<>(Collections.nCopies(CELLS - stacks.length, ItemStack.EMPTY));
		cells.addAll(Arrays.asList(stacks));
		return CraftingInput.of(SIDE, SIDE, cells);
	}

	private static Optional<RecipeHolder<CraftingRecipe>> recipe(GameTestHelper h, CraftingInput input) {
		return h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
	}

	private static ItemStack made(GameTestHelper h, ItemStack... stacks) {
		CraftingInput input = grid(stacks);
		ItemStack result = recipe(h, input).orElseThrow(() -> h.assertionException("no recipe")).value().assemble(input);
		h.assertTrue(result.is(ModItems.AUDIO_CABLE), "cable made");
		h.assertValueEqual(result.getCount(), 1, "one cable made");
		return result;
	}

	private static void made(GameTestHelper h, DyedItemColor color, ItemStack... stacks) {
		h.assertValueEqual(made(h, stacks).get(DataComponents.DYED_COLOR), color, "colour made");
	}

	private static void refused(GameTestHelper h, String what, ItemStack... stacks) {
		h.assertTrue(recipe(h, grid(stacks)).isEmpty(), what + " refused");
	}

	@GameTest
	public void dyesOneCable(GameTestHelper h) {
		made(h, color(null, DyeColor.RED), cable(), dye(DyeColor.RED));
		made(h, color(null, DyeColor.RED, DyeColor.BLUE), dye(DyeColor.RED), cable(), dye(DyeColor.BLUE));
		made(h, color(color(null, DyeColor.RED), DyeColor.BLUE), cable(DyeColor.RED), dye(DyeColor.BLUE));
		refused(h, "two cables", cable(), cable(), dye(DyeColor.RED));
		refused(h, "a cable alone", cable());
		refused(h, "anything else", cable(), dye(DyeColor.RED), new ItemStack(Items.STONE));
		h.succeed();
	}

	@GameTest
	public void dyeingKeepsTheRestOfTheCable(GameTestHelper h) {
		ItemStack named = cable();
		named.set(DataComponents.CUSTOM_NAME, Component.literal("FOH"));
		h.assertValueEqual(made(h, named, dye(DyeColor.RED)).getHoverName().getString(), "FOH", "name kept");
		h.succeed();
	}

	@GameTest
	public void cableCrafts(GameTestHelper h) {
		ComponentsGameTest.crafted(h, "audio_cable", 2, null, ModItems.CABLE_SHEATH, null, ModItems.MALE_CONNECTOR,
				ModItems.COPPER_WIRE, ModItems.MALE_CONNECTOR);
		h.succeed();
	}
}
