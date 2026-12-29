package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.RaveBlocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;

/** The colour of a rave speaker, which its inside keeps when the grille goes, unlike the other speakers. */
public class RaveColorGameTest {
	/** The main half of a speaker facing north; its filler is west of it. */
	private static final BlockPos POS = new BlockPos(3, 2, 2);
	private static final BlockPos FILLER = POS.west();
	private static final BlockPos OTHER = new BlockPos(3, 2, 6);
	private static final int RGB = 0xFFFFFF;
	private static final int RED = 0xB02E26;
	private static final int BLUE = 0x3C44AA;
	private static final int GRILLE_BLACK = 0x57575B;
	private static final int PAINT_BLACK = 0x393735;

	private static ItemStack blue(ItemStack stack) {
		stack.set(DataComponents.DYED_COLOR, new DyedItemColor(BLUE));
		return stack;
	}

	private static void assertColor(GameTestHelper h, int color, String message) {
		h.assertValueEqual(RaveWallGameTest.speaker(h, POS).fabricColor() & RGB, color, message);
	}

	/** Dyes the speaker at {@code pos} blue, then takes its grille off, which must be blue. */
	private static void takeBlueGrille(GameTestHelper h, ServerPlayer player, BlockPos pos) {
		RaveWallGameTest.speaker(h, pos).setDyedColor(new DyedItemColor(BLUE));
		player.getInventory().clearContent();
		click(h, player, pos, ItemStack.EMPTY, true);
		h.assertBlockProperty(pos, LinkedSpeakerBlock.GRILLE, false);
		h.assertTrue(player.getInventory().contains(blue(new ItemStack(ModItems.SPEAKER_GRILLE))), "blue grille taken");
	}

	@GameTest
	public void theColourStaysWithoutTheGrille(GameTestHelper h) {
		ServerPlayer player = RaveWallGameTest.ready(h);
		h.setBlock(OTHER, LineArrayBlocks.FESTIVAL_SUB);
		takeBlueGrille(h, player, OTHER);
		h.assertTrue(RaveWallGameTest.speaker(h, OTHER).dyedColor() == null, "a festival sub's colour goes with its grille");
		RaveWallGameTest.place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		takeBlueGrille(h, player, POS);
		assertColor(h, BLUE, "without its grille");
		click(h, player, POS, new ItemStack(ModItems.SPEAKER_GRILLE), false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, true);
		assertColor(h, BLUE, "with an undyed grille");
		takeBlueGrille(h, player, POS);
		click(h, player, POS, LinkedSpeakerGameTest.dyed(new ItemStack(ModItems.SPEAKER_GRILLE)), false);
		assertColor(h, RED, "with a red grille");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aBareSpeakerKeepsItsColour(GameTestHelper h) {
		ServerPlayer player = RaveWallGameTest.ready(h);
		RaveWallGameTest.place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		h.setBlock(POS, h.getBlockState(POS).setValue(LinkedSpeakerBlock.GRILLE, false));
		RaveWallGameTest.speaker(h, POS).setDyedColor(new DyedItemColor(BLUE));
		ItemStack dropped = LinkedSpeakerGameTest.broken(h, POS);
		assertBareBlue(h, dropped, "dropped");
		click(h, player, POS.below(), dropped, false);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		assertColor(h, BLUE, "placed again");
		assertBareBlue(h, h.getBlockState(FILLER).getCloneItemStack(h.getLevel(), h.absolutePos(FILLER), false), "copied");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static void assertBareBlue(GameTestHelper h, ItemStack stack, String message) {
		h.assertValueEqual(stack.get(ModDataComponents.GRILLE), false, message + " without its grille");
		h.assertValueEqual(stack.get(DataComponents.DYED_COLOR), new DyedItemColor(BLUE), message + " colour");
	}

	@GameTest
	public void aBareSpeakerDyes(GameTestHelper h) {
		for (Block block : RaveBlocks.all()) {
			ItemStack bare = new ItemStack(block);
			bare.set(ModDataComponents.GRILLE, false);
			ItemStack made = LinkedSpeakerGameTest.craft(h, bare, new ItemStack(Items.DYE.pick(DyeColor.BLUE)))
					.orElse(ItemStack.EMPTY);
			h.assertTrue(made.is(block.asItem()), block + " dyed");
			h.assertValueEqual(made.get(ModDataComponents.GRILLE), false, block + " still without its grille");
			h.assertValueEqual(made.get(DataComponents.DYED_COLOR).rgb() & RGB, BLUE, block + " colour");
		}
		h.succeed();
	}

	@GameTest
	public void grilleOnTheFiller(GameTestHelper h) {
		ServerPlayer player = RaveWallGameTest.ready(h);
		RaveWallGameTest.place(h, RaveBlocks.SUB, POS, Direction.NORTH);
		assertColor(h, GRILLE_BLACK, "undyed grille");
		click(h, player, FILLER, ItemStack.EMPTY, true);
		h.assertBlockProperty(POS, LinkedSpeakerBlock.GRILLE, false);
		h.assertTrue(player.getInventory().contains(new ItemStack(ModItems.SPEAKER_GRILLE)), "grille taken");
		assertColor(h, PAINT_BLACK, "undyed inside");
		ItemStack picked = h.getBlockState(FILLER).getCloneItemStack(h.getLevel(), h.absolutePos(FILLER), false);
		h.assertValueEqual(picked.get(ModDataComponents.GRILLE), false, "picked from the filler without its grille");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
