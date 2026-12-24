package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModCreativeTabs;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.RaveBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Tops and subs: their grille, what they stand on, their items and recipes. */
public class LinkedSpeakerGameTest {
	private static final BlockPos POS = new BlockPos(1, 2, 1);
	private static final int RED = 0xB02E26;
	private static final int RGB = 0xFFFFFF;

	@GameTest
	public void grilleGoesToTheHandAndBack(GameTestHelper h) {
		place(h, ModBlocks.RUBBER_TOP, POS);
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS, ItemStack.EMPTY, true);
		h.assertTrue(player.getInventory().contains(new ItemStack(ModItems.SPEAKER_GRILLE)), "grille taken");
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		ItemStack red = dyed(new ItemStack(ModItems.SPEAKER_GRILLE));
		click(h, player, POS, red, false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, true);
		h.assertValueEqual(speaker(h).fabricColor() & RGB, RED, "grille colour");
		h.assertTrue(red.isEmpty(), "grille used");
		ItemStack second = new ItemStack(ModItems.SPEAKER_GRILLE);
		click(h, player, POS, second, false);
		h.assertValueEqual(second.getCount(), 1, "no second grille");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void theItemKeepsItsGrilleOrItsAbsence(GameTestHelper h) {
		place(h, ModBlocks.RUBBER_TOP, POS);
		ServerPlayer player = Clicks.player(h);
		click(h, player, POS, ItemStack.EMPTY, true);
		player.getInventory().clearContent();
		ItemStack bare = broken(h, POS);
		h.assertValueEqual(bare.get(ModDataComponents.GRILLE), false, "dropped bare");
		h.assertFalse(bare.has(DataComponents.DYED_COLOR), "no colour left");
		click(h, player, POS.below(), bare, false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		click(h, player, POS, dyed(new ItemStack(ModItems.SPEAKER_GRILLE)), false);
		ItemStack red = broken(h, POS);
		h.assertValueEqual(red.get(ModDataComponents.GRILLE), true, "dropped with its grille");
		h.assertValueEqual(red.get(DataComponents.DYED_COLOR).rgb() & RGB, RED, "dropped colour");
		click(h, player, POS.below(), red, false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, true);
		h.assertValueEqual(speaker(h).fabricColor() & RGB, RED, "colour placed again");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void dyeingNeedsAGrille(GameTestHelper h) {
		ItemStack red = new ItemStack(Items.DYE.pick(DyeColor.RED));
		for (Block block : ModBlocks.linkedSpeakers()) {
			ItemStack made = craft(h, new ItemStack(block), red).orElse(ItemStack.EMPTY);
			h.assertTrue(made.is(block.asItem()), block + " dyed");
			h.assertValueEqual(made.get(DataComponents.DYED_COLOR).rgb() & RGB, RED, block + " colour");
			if (!RaveBlocks.all().contains(block)) {
				ItemStack bare = new ItemStack(block);
				bare.set(ModDataComponents.GRILLE, false);
				h.assertTrue(craft(h, bare, red).isEmpty(), block + " without grille is not dyed");
			}
		}
		ItemStack grille = craft(h, new ItemStack(ModItems.SPEAKER_GRILLE), red,
				new ItemStack(Items.DYE.pick(DyeColor.BLUE))).orElse(ItemStack.EMPTY);
		h.assertTrue(grille.is(ModItems.SPEAKER_GRILLE), "grille dyed");
		h.assertValueEqual(grille.getCount(), 1, "one grille");
		h.assertTrue(grille.has(DataComponents.DYED_COLOR), "grille coloured");
		h.succeed();
	}

	@GameTest
	public void subRefusedOnATopAndOnAStand(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		for (Block below : List.of(ModBlocks.RUBBER_TOP, ModBlocks.SPEAKER_TRUSS)) {
			place(h, below, POS);
			ItemStack sub = new ItemStack(ModBlocks.RUBBER_SUB);
			click(h, player, POS, sub, false);
			h.assertBlockPresent(Blocks.AIR, POS.above());
			h.assertValueEqual(sub.getCount(), 1, "sub kept");
			ItemStack top = new ItemStack(ModBlocks.MOLDED_TOP);
			click(h, player, POS, top, false);
			h.assertBlockPresent(ModBlocks.MOLDED_TOP, POS.above());
			h.setBlock(POS.above(), Blocks.AIR);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void removingTheSupportDropsTheTop(GameTestHelper h) {
		place(h, ModBlocks.SPEAKER_TRUSS, POS);
		h.setBlock(POS.above(), ModBlocks.RUBBER_TOP);
		h.getLevel().destroyBlock(h.absolutePos(POS), false);
		h.assertBlockPresent(Blocks.AIR, POS.above());
		h.assertItemEntityCountIs(ModBlocks.RUBBER_TOP.asItem(), POS.above(), 2, 1);
		h.succeed();
	}

	@GameTest
	public void creativeTabOrder(GameTestHelper h) {
		CreativeModeTab tab = ModCreativeTabs.RAVECRAFT;
		tab.buildContents(new CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(), false,
				h.getLevel().registryAccess()));
		List<Item> items = tab.getDisplayItems().stream().map(ItemStack::getItem).toList();
		List<ItemLike> expected = new ArrayList<>(List.of(ModBlocks.PORTABLE_SPEAKER, ModBlocks.PARTY_SPEAKER,
				ModBlocks.MEDIA_PLAYER, AmpBlocks.COMPACT, AmpBlocks.TOURING, AmpBlocks.FESTIVAL, AmpBlocks.SYSTEM_PROCESSOR,
				AmpBlocks.LINE_SPLITTER,
				MixerBlocks.ANALOG,
				MixerBlocks.DIGITAL));
		expected.addAll(HomeSpeakerBlocks.all());
		expected.addAll(List.of(ModBlocks.RUBBER_TOP, ModBlocks.RUBBER_SUB, ModBlocks.MOLDED_TOP,
				ModBlocks.MOLDED_SUB, LineArrayBlocks.SPEAKER, LineArrayBlocks.FESTIVAL_SUB,
				LineArrayBlocks.BUMPER, LineArrayBlocks.HOIST, RaveBlocks.SUB, RaveBlocks.MID, RaveBlocks.HIGH,
				ModBlocks.SPEAKER_TRIPOD, ModBlocks.SPEAKER_TRUSS,
				ModItems.AUDIO_CABLE, ModItems.NETWORK_TESTER, ModItems.HOIST_REMOTE));
		expected.addAll(ModBlocks.machines());
		expected.addAll(ModItems.components());
		expected.add(ModItems.SPEAKER_GRILLE);
		expected.add(ModItems.BLANK_MOLD);
		expected.addAll(ModItems.molds());
		expected.addAll(List.of(ModItems.BITUMEN, ModItems.RAW_NEODYMIUM, ModBlocks.RAW_NEODYMIUM_BLOCK,
				ModItems.NEODYMIUM_INGOT, ModBlocks.NEODYMIUM_BLOCK, ModItems.SILICON, ModBlocks.SILICON_BLOCK,
				ModItems.SILICON_WAFER));
		expected.addAll(ModBlocks.ores());
		expected.addAll(ModBlocks.shaleFamily());
		h.assertValueEqual(items, expected.stream().map(ItemLike::asItem).toList(), "the tab order");
		h.succeed();
	}

	@GameTest
	public void speakersCraft(GameTestHelper h) {
		ItemLike sheet = ModItems.PLASTIC_SHEET;
		ItemLike casing = ModItems.PLASTIC_CASING;
		ItemLike bars = Items.IRON_BARS;
		ComponentsGameTest.crafted(h, "speaker_grille", 4, sheet, bars, sheet, bars, Items.COPPER_INGOT, bars, sheet,
				bars, sheet);
		top(h, "rubber_top", sheet);
		top(h, "molded_top", casing);
		sub(h, "rubber_sub", sheet);
		sub(h, "molded_sub", casing);
		lineArray(h, casing);
		ItemLike iron = Items.IRON_INGOT;
		ComponentsGameTest.crafted(h, "speaker_truss", 2, iron, bars, iron, bars, null, bars, iron, bars, iron);
		ItemStack red = dyed(new ItemStack(ModItems.SPEAKER_GRILLE));
		ItemStack s = new ItemStack(sheet);
		ItemStack made = craft(h, s, new ItemStack(ModItems.HORN_DRIVER), s, red,
				new ItemStack(ModItems.WOOFER), new ItemStack(ModItems.PASSIVE_CROSSOVER), s, s,
				new ItemStack(ModItems.FEMALE_CONNECTOR)).orElse(ItemStack.EMPTY);
		h.assertTrue(made.is(ModBlocks.RUBBER_TOP.asItem()), "a red grille makes a top too");
		h.assertFalse(made.has(DataComponents.DYED_COLOR), "always a black grille");
		h.succeed();
	}

	private static void lineArray(GameTestHelper h, ItemLike casing) {
		ComponentsGameTest.crafted(h, "line_array", 1, casing, ModItems.LARGE_HORN_DRIVER, casing, ModItems.WOOFER,
				ModItems.SPEAKER_GRILLE, ModItems.WOOFER, ModItems.PASSIVE_CROSSOVER, ModItems.LARGE_HORN_DRIVER,
				ModItems.FEMALE_CONNECTOR);
		ComponentsGameTest.crafted(h, "festival_sub", 1, casing, casing, casing, ModItems.LARGE_WOOFER,
				ModItems.SPEAKER_GRILLE, ModItems.LARGE_WOOFER, ModItems.PASSIVE_CROSSOVER, casing,
				ModItems.FEMALE_CONNECTOR);
		ComponentsGameTest.crafted(h, "line_array_bumper", 1, Items.IRON_CHAIN, null, Items.IRON_CHAIN,
				Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT);
		ComponentsGameTest.crafted(h, "chain_hoist", 1, Items.IRON_INGOT, ModItems.NEODYMIUM_MAGNET, Items.IRON_INGOT,
				Items.IRON_CHAIN, Items.REDSTONE, Items.IRON_CHAIN, null, Items.IRON_CHAIN, null);
		ComponentsGameTest.crafted(h, "hoist_remote", 1, Items.STONE_BUTTON, Items.REDSTONE, casing);
	}

	@GameTest
	public void theTopNeedsTheCrossover(GameTestHelper h) {
		ItemStack s = new ItemStack(ModItems.PLASTIC_SHEET);
		ItemStack made = craft(h, s, new ItemStack(ModItems.HORN_DRIVER), s, new ItemStack(ModItems.SPEAKER_GRILLE),
				new ItemStack(ModItems.WOOFER), new ItemStack(ModItems.AMPLIFIER_BOARD), s, s,
				new ItemStack(ModItems.FEMALE_CONNECTOR)).orElse(ItemStack.EMPTY);
		h.assertTrue(made.isEmpty(), "an amplifier board no longer makes a top");
		h.succeed();
	}

	private static void top(GameTestHelper h, String name, ItemLike body) {
		ComponentsGameTest.crafted(h, name, 1, body, ModItems.HORN_DRIVER, body, ModItems.SPEAKER_GRILLE,
				ModItems.WOOFER, ModItems.PASSIVE_CROSSOVER, body, body, ModItems.FEMALE_CONNECTOR);
	}

	private static void sub(GameTestHelper h, String name, ItemLike body) {
		ComponentsGameTest.crafted(h, name, 1, body, body, body, ModItems.SPEAKER_GRILLE,
				ModItems.LARGE_WOOFER, ModItems.PASSIVE_CROSSOVER, body, body, ModItems.FEMALE_CONNECTOR);
	}

	/** Sets {@code block} at {@code pos}, on a stone floor. */
	static void place(GameTestHelper h, Block block, BlockPos pos) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, block);
	}

	/** {@code stack} dyed red. */
	static ItemStack dyed(ItemStack stack) {
		stack.set(DataComponents.DYED_COLOR, new DyedItemColor(RED));
		return stack;
	}

	private static LinkedSpeakerBlockEntity speaker(GameTestHelper h) {
		return h.getBlockEntity(POS, LinkedSpeakerBlockEntity.class);
	}

	/** Breaks the block at {@code pos} and takes what it drops. */
	static ItemStack broken(GameTestHelper h, BlockPos pos) {
		h.getLevel().destroyBlock(h.absolutePos(pos), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, pos, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack stack = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		return stack;
	}

	/** What the grid crafts: up to 9 items, in rows of 3 when there are 9, otherwise in one row. */
	static Optional<ItemStack> craft(GameTestHelper h, ItemStack... items) {
		int width = items.length == 9 ? 3 : items.length;
		CraftingInput input = CraftingInput.of(width, items.length / width, List.of(items));
		return h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
				.map(holder -> holder.value().assemble(input));
	}
}
