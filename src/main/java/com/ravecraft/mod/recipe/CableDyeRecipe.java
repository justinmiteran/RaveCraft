package com.ravecraft.mod.recipe;

import com.mojang.serialization.MapCodec;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Dyes one to eight cables of the same colour with one or more dyes, whatever their cells. */
public class CableDyeRecipe extends CustomRecipe {
	/** How many cables go at once: every cell of the table but one for a dye. */
	public static final int MAX_CABLES = 8;
	private static final CableDyeRecipe INSTANCE = new CableDyeRecipe();
	/** The formats of the recipe, which has nothing to say. */
	public static final RecipeSerializer<CableDyeRecipe> SERIALIZER =
			new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, CableDyeRecipe>unit(INSTANCE));

	/** Cables of another colour than the first one are refused. */
	@Override
	public boolean matches(CraftingInput input, Level level) {
		List<ItemStack> cables = cables(input);
		List<ItemStack> dyes = dyes(input);
		return !dyes.isEmpty() && cables.size() + dyes.size() == input.ingredientCount() && dyedTogether(cables);
	}

	private static boolean dyedTogether(List<ItemStack> cables) {
		return cables.size() <= MAX_CABLES && cables.stream().mapToInt(AudioCableItem::color).distinct().count() == 1;
	}

	private static List<ItemStack> cables(CraftingInput input) {
		return input.items().stream().filter(stack -> stack.is(ModItems.AUDIO_CABLE)).toList();
	}

	private static List<ItemStack> dyes(CraftingInput input) {
		return input.items().stream()
				.filter(stack -> stack.is(ConventionalItemTags.DYES) && stack.has(DataComponents.DYE)).toList();
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		List<ItemStack> cables = cables(input);
		List<DyeColor> dyes = dyes(input).stream()
				.map(stack -> stack.getOrDefault(DataComponents.DYE, DyeColor.WHITE)).toList();
		return cables.isEmpty() || dyes.isEmpty() ? ItemStack.EMPTY : dyed(cables.getFirst(), cables.size(), dyes);
	}

	/**
	 * Cables dyed again.
	 *
	 * @param cable one of them before, whose other components are kept
	 * @param count how many
	 * @param dyes the dyes added
	 * @return the dyed cables
	 */
	public static ItemStack dyed(ItemStack cable, int count, List<DyeColor> dyes) {
		ItemStack result = cable.copyWithCount(count);
		result.set(DataComponents.DYED_COLOR, DyedItemColor.applyDyes(cable.get(DataComponents.DYED_COLOR), dyes));
		return result;
	}

	@Override
	public RecipeSerializer<CableDyeRecipe> getSerializer() {
		return SERIALIZER;
	}
}
