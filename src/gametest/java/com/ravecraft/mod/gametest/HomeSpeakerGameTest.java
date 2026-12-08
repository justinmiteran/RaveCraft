package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;

/** The bookshelf speakers and home subs: their wood colour, their grille, where they stand and their recipes. */
public class HomeSpeakerGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);
	private static final int RGB = 0xFFFFFF;
	private static final int CHERRY_PINK = 0xF38BAA;
	private static final int BLUE = 0x3C44AA;

	@GameTest
	public void aNewSpeakerShowsItsWoodColour(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.CHERRY), POS);
		h.assertValueEqual(h.getBlockEntity(POS, LinkedSpeakerBlockEntity.class).fabricColor() & RGB, CHERRY_PINK,
				"wood colour");
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS, ItemStack.EMPTY, true);
		ItemStack grille = ItemStack.EMPTY;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(ModItems.SPEAKER_GRILLE)) {
				grille = player.getInventory().getItem(i);
			}
		}
		h.assertFalse(grille.isEmpty(), "grille taken");
		h.assertValueEqual(grille.get(DataComponents.DYED_COLOR).rgb() & RGB, CHERRY_PINK, "grille colour");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aDyedGrilleSurvivesMiddleClick(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), POS);
		h.getBlockEntity(POS, LinkedSpeakerBlockEntity.class).setDyedColor(new DyedItemColor(BLUE));
		ItemStack clone = h.getBlockState(POS).getCloneItemStack(h.getLevel(), h.absolutePos(POS), false);
		h.assertValueEqual(clone.get(DataComponents.DYED_COLOR).rgb() & RGB, BLUE, "colour kept");
		h.assertValueEqual(clone.get(ModDataComponents.GRILLE), true, "grille kept");
		h.succeed();
	}

	@GameTest
	public void homeSpeakersStandWhereTheyMay(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		LinkedSpeakerGameTest.place(h, ModBlocks.SPEAKER_TRIPOD, POS);
		click(h, player, POS, new ItemStack(HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK)), false);
		h.assertBlockPresent(Blocks.AIR, POS.above());
		click(h, player, POS, new ItemStack(HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK)), false);
		h.assertBlockPresent(HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), POS.above());
		h.setBlock(POS, Blocks.STONE);
		h.setBlock(POS.above(), HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.BIRCH));
		click(h, player, POS.above(), new ItemStack(ModBlocks.RUBBER_TOP), false);
		h.assertBlockPresent(Blocks.AIR, POS.above(2));
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void eachRecipeGivesItsWood(GameTestHelper h) {
		ItemStack planks = new ItemStack(Items.SPRUCE_PLANKS);
		ItemStack grille = new ItemStack(ModItems.SPEAKER_GRILLE);
		ItemStack made = craft(h, planks, grille, planks, new ItemStack(ModItems.HORN_DRIVER),
				new ItemStack(ModItems.AMPLIFIER_BOARD), new ItemStack(ModItems.SPEAKER_DRIVER), planks,
				new ItemStack(ModItems.FEMALE_CONNECTOR), planks);
		h.assertTrue(made.is(HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.SPRUCE).asItem()),
				"spruce bookshelf speaker");
		h.assertFalse(made.has(DataComponents.DYED_COLOR), "left to the wood colour");
		ItemStack bamboo = new ItemStack(Items.BAMBOO_PLANKS);
		ItemStack homeSub = craft(h, bamboo, grille, bamboo, bamboo, new ItemStack(ModItems.LARGE_WOOFER), bamboo,
				new ItemStack(ModItems.AMPLIFIER_BOARD), new ItemStack(ModItems.FEMALE_CONNECTOR), bamboo);
		h.assertTrue(homeSub.is(HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.BAMBOO).asItem()),
				"bamboo home sub");
		h.succeed();
	}

	/** What the 3 by 3 grid crafts, or an empty stack. */
	private static ItemStack craft(GameTestHelper h, ItemStack... items) {
		CraftingInput input = CraftingInput.of(3, 3, List.of(items));
		return h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
				.map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
	}
}
