package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import com.ravecraft.mod.world.audio.StreamSessions;
import java.util.List;
import java.util.UUID;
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
	private static final BlockPos LEFT = new BlockPos(7, 2, 1);
	private static final BlockPos RIGHT = new BlockPos(7, 2, 3);
	private static final BlockPos SUB = new BlockPos(7, 2, 5);
	private static final BlockPos NEXT = new BlockPos(8, 2, 1);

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
		click(h, player, POS, new ItemStack(ModItems.SPEAKER_GRILLE), false);
		h.assertValueEqual(h.getBlockEntity(POS, LinkedSpeakerBlockEntity.class).fabricColor() & RGB, CHERRY_PINK,
				"an undyed grille takes the wood colour");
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
		ItemStack cherry = new ItemStack(Items.CHERRY_PLANKS);
		ItemStack woofer = new ItemStack(ModItems.WOOFER);
		ItemStack tower = craft(h, cherry, grille, cherry, woofer, new ItemStack(ModItems.AMPLIFIER_BOARD), woofer,
				new ItemStack(ModItems.HORN_DRIVER), new ItemStack(ModItems.FEMALE_CONNECTOR), cherry);
		h.assertTrue(tower.is(HomeSpeakerBlocks.of(SpeakerKind.TOWER, HomeSpeakerWood.CHERRY).asItem()),
				"cherry tower speaker");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void mixedWoodsGroup(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), LEFT);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.SPRUCE), NEXT);
		CableNetworkGameTest.link(h, POS, 0, LEFT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, LEFT, 1, NEXT, 0, Segment.NO_COLOR);
		UUID id = playing(h, owner, ChannelLayout.MONO);
		h.runAfterDelay(3, () -> {
			List<Integer> sizes = SpeakerHosts.of(h.getLevel().getServer()).handle(id).orElseThrow().groupSizes();
			h.assertValueEqual(sizes, List.of(2, 2), "one group across two woods");
			SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
		});
	}

	@GameTest(maxTicks = 40)
	public void stereoPair(GameTestHelper h) {
		ServerPlayer owner = Clicks.player(h);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, POS);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), LEFT);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), RIGHT);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), SUB);
		CableNetworkGameTest.link(h, POS, 0, LEFT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, POS, 1, RIGHT, 0, Segment.NO_COLOR);
		CableNetworkGameTest.link(h, RIGHT, 1, SUB, 0, Segment.NO_COLOR);
		UUID id = playing(h, owner, ChannelLayout.STEREO);
		int session = StreamSessions.of(h.getLevel().getServer()).table().byKey(id).orElseThrow().id();
		List<OutputChannel> channels = StreamOutputNotices.of(h.getLevel().getServer()).noticeOf(session).orElseThrow()
				.outputs().stream().map(StreamOutputsNotice.Output::channel).toList();
		h.assertValueEqual(channels, List.of(OutputChannel.LEFT, OutputChannel.RIGHT, OutputChannel.BOTH), "channels");
		SharedQueueGameTest.finish(h, h.absolutePos(POS), owner);
	}

	/** The powered media player at {@link #POS}, set to {@code layout} and playing. Returns its id. */
	private static UUID playing(GameTestHelper h, ServerPlayer owner, ChannelLayout layout) {
		SpeakerBlockEntity player = h.getBlockEntity(POS, SpeakerBlockEntity.class);
		player.togglePower();
		UUID id = player.data().id();
		SpeakerCommands.command(owner, id, Command.LAYOUT, layout.ordinal());
		CarriedSpeakerGameTest.play(h, owner, id);
		return id;
	}

	/** What the 3 by 3 grid crafts, or an empty stack. */
	private static ItemStack craft(GameTestHelper h, ItemStack... items) {
		CraftingInput input = CraftingInput.of(3, 3, List.of(items));
		return h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
				.map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
	}
}
