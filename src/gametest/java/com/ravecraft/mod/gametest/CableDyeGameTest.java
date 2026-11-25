package com.ravecraft.mod.gametest;

import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.item.AudioCableItem;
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

/** Dyeing one to eight cables at once. */
public class CableDyeGameTest {
	private static final int CELLS = 9;
	private static final int SIDE = 3;

	private static ItemStack dye(DyeColor color) {
		return new ItemStack(Items.DYE.pick(color));
	}

	private static ItemStack cable(DyeColor... dyes) {
		ItemStack stack = new ItemStack(ModItems.AUDIO_CABLE);
		if (dyes.length > 0) {
			stack.set(DataComponents.DYED_COLOR, DyedItemColor.applyDyes((DyedItemColor) null, List.of(dyes)));
		}
		return stack;
	}

	/** A full grid with {@code stacks} in its last cells. */
	private static CraftingInput grid(ItemStack... stacks) {
		List<ItemStack> cells = new ArrayList<>(Collections.nCopies(CELLS - stacks.length, ItemStack.EMPTY));
		cells.addAll(Arrays.asList(stacks));
		return CraftingInput.of(SIDE, SIDE, cells);
	}

	private static ItemStack[] with(int cables, ItemStack... others) {
		List<ItemStack> all = new ArrayList<>(Collections.nCopies(cables, cable()));
		all.addAll(Arrays.asList(others));
		return all.toArray(ItemStack[]::new);
	}

	private static Optional<RecipeHolder<CraftingRecipe>> recipe(GameTestHelper h, CraftingInput input) {
		return h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
	}

	private static ItemStack made(GameTestHelper h, ItemStack... stacks) {
		CraftingInput input = grid(stacks);
		CraftingRecipe recipe = recipe(h, input).orElseThrow(() -> h.assertionException("no recipe")).value();
		h.assertTrue(recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty), "nothing left in the grid");
		return recipe.assemble(input);
	}

	private static void made(GameTestHelper h, int count, DyedItemColor color, ItemStack... stacks) {
		ItemStack result = made(h, stacks);
		h.assertTrue(result.is(ModItems.AUDIO_CABLE), "cables made");
		h.assertValueEqual(result.getCount(), count, "cables made");
		h.assertValueEqual(result.get(DataComponents.DYED_COLOR), color, "colour made");
	}

	private static void refused(GameTestHelper h, String what, ItemStack... stacks) {
		h.assertTrue(recipe(h, grid(stacks)).isEmpty(), what + " refused");
	}

	@GameTest
	public void dyesOneToEightCables(GameTestHelper h) {
		DyedItemColor red = DyedItemColor.applyDyes((DyedItemColor) null, List.of(DyeColor.RED));
		made(h, 1, red, with(1, dye(DyeColor.RED)));
		made(h, 8, red, with(8, dye(DyeColor.RED)));
		made(h, 3, DyedItemColor.applyDyes((DyedItemColor) null, List.of(DyeColor.RED, DyeColor.BLUE)),
				with(3, dye(DyeColor.RED), dye(DyeColor.BLUE)));
		made(h, 2, DyedItemColor.applyDyes(red, List.of(DyeColor.BLUE)),
				cable(DyeColor.RED), dye(DyeColor.BLUE), cable(DyeColor.RED));
		refused(h, "two colours", cable(DyeColor.RED), cable(), dye(DyeColor.BLUE));
		refused(h, "nine cables", with(CELLS));
		refused(h, "dyes alone", dye(DyeColor.BLACK), dye(DyeColor.GREEN));
		refused(h, "anything else", cable(), dye(DyeColor.RED), new ItemStack(Items.STONE));
		h.succeed();
	}

	@GameTest
	public void dyeingKeepsTheRestOfTheFirstCable(GameTestHelper h) {
		ItemStack named = cable();
		named.set(DataComponents.CUSTOM_NAME, Component.literal("FOH"));
		ItemStack result = made(h, named, cable(), dye(DyeColor.RED));
		h.assertValueEqual(result.getHoverName().getString(), "FOH", "name kept");
		h.assertFalse(AudioCableItem.color(result) == Segment.NO_COLOR, "dyed");
		h.succeed();
	}

	@GameTest
	public void cableCrafts(GameTestHelper h) {
		ComponentsGameTest.crafted(h, "audio_cable", 2, null, ModItems.CABLE_SHEATH, null, ModItems.MALE_CONNECTOR,
				ModItems.COPPER_WIRE, ModItems.MALE_CONNECTOR);
		h.succeed();
	}
}
