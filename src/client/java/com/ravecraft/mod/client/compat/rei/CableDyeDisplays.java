package com.ravecraft.mod.client.compat.rei;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.recipe.CableDyeRecipe;
import com.ravecraft.mod.registry.ModItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The REI pages of the cable dyeing recipe: eight cables and one dye, for each dye. */
final class CableDyeDisplays {
	private CableDyeDisplays() {
	}

	/** One page per dye. */
	static List<Display> pages() {
		return Arrays.stream(DyeColor.values()).map(CableDyeDisplays::page).toList();
	}

	private static Display page(DyeColor dye) {
		List<EntryIngredient> inputs = new ArrayList<>(
				Collections.nCopies(CableDyeRecipe.MAX_CABLES, EntryIngredients.of(ModItems.AUDIO_CABLE)));
		inputs.add(EntryIngredients.of(Items.DYE.pick(dye)));
		ItemStack dyed = CableDyeRecipe.dyed(new ItemStack(ModItems.AUDIO_CABLE), CableDyeRecipe.MAX_CABLES, List.of(dye));
		return new DefaultCustomShapelessDisplay(inputs, List.of(EntryIngredients.of(dyed)),
				Optional.of(RaveCraft.id("rei/cable_dye/" + dye.getSerializedName())));
	}
}
