package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.TripodBlock;
import com.ravecraft.mod.block.TripodLift;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.Tripod;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableDevice;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The tripod: raising and lowering it with the top it carries, and breaking it. */
public class TripodGameTest {
	private static final BlockPos BASE = new BlockPos(3, 2, 3);
	private static final BlockPos PLAYER = new BlockPos(1, 2, 3);
	private static final int RED = 0xB02E26;
	private static final int REACH = 8;

	/** A tripod {@code height} blocks high. */
	private static void tripod(GameTestHelper h, int height) {
		LinkedSpeakerGameTest.place(h, ModBlocks.SPEAKER_TRIPOD, BASE);
		for (int i = 1; i < height; i++) {
			moved(h, true, Tripod.Move.OK);
		}
		shape(h, height);
	}

	private static void moved(GameTestHelper h, boolean up, Tripod.Move expected) {
		BlockPos base = h.absolutePos(BASE);
		Tripod.Move move = up ? TripodLift.raise(h.getLevel(), base) : TripodLift.lower(h.getLevel(), base);
		h.assertValueEqual(move, expected, up ? "raised" : "lowered");
	}

	private static void shape(GameTestHelper h, int height) {
		for (int part = 0; part < height; part++) {
			h.assertBlockPresent(ModBlocks.SPEAKER_TRIPOD, BASE.above(part));
			h.assertBlockProperty(BASE.above(part), TripodBlock.HEIGHT, height);
			h.assertBlockProperty(BASE.above(part), TripodBlock.PART, part);
		}
		h.assertFalse(h.getBlockState(BASE.above(height)).is(ModBlocks.SPEAKER_TRIPOD), "nothing above the plate");
	}

	/** Puts a top with a red grille, named FOH, on the plate. */
	private static void redTop(GameTestHelper h, int height) {
		BlockPos pos = BASE.above(height);
		ServerPlayer player = Clicks.player(h);
		ItemStack stack = LinkedSpeakerGameTest.dyed(new ItemStack(ModBlocks.RUBBER_TOP));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("FOH"));
		Clicks.click(h, player, pos.below(), stack, true);
		SharedQueueGameTest.leave(h, player);
		h.assertBlockPresent(ModBlocks.RUBBER_TOP, pos);
	}

	private static int color(GameTestHelper h, int height) {
		return h.getBlockEntity(BASE.above(height), LinkedSpeakerBlockEntity.class).fabricColor();
	}

	private static Optional<Integer> cable(GameTestHelper h, int height) {
		return CableNetworkGameTest.network(h).graph()
				.at(new SocketRef(CableDevice.pos(h.absolutePos(BASE.above(height))), 0)).map(Segment::color);
	}

	private static int dropped(GameTestHelper h, Item item) {
		return h.getEntities(EntityTypes.ITEM, BASE, REACH).stream().filter(e -> e.getItem().is(item))
				.mapToInt(e -> e.getItem().getCount()).sum();
	}

	@GameTest(maxTicks = 40)
	public void raisesAndLowersAWiredTop(GameTestHelper h) {
		tripod(h, 1);
		redTop(h, 1);
		BlockState top = h.getBlockState(BASE.above());
		int red = color(h, 1);
		h.assertFalse(red == LinkedSpeakerBlock.DEFAULT_COLOR, "grille dyed");
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		CableNetworkGameTest.link(h, PLAYER, 0, BASE.above(), 0, RED);
		h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).togglePower();
		h.runAfterDelay(2, () -> {
			moved(h, true, Tripod.Move.OK);
			moved(h, true, Tripod.Move.OK);
			shape(h, 3);
			moved(h, false, Tripod.Move.OK);
			shape(h, 2);
		});
		h.runAfterDelay(4, () -> {
			h.assertValueEqual(h.getBlockState(BASE.above(2)), top, "top, dark without an amp");
			h.assertValueEqual(color(h, 2), red, "grille colour");
			h.assertValueEqual(cable(h, 2), Optional.of(RED), "cable");
			h.assertBlockPresent(Blocks.AIR, BASE.above(3));
			h.assertTrue(h.getEntities(EntityTypes.ITEM, BASE, REACH).isEmpty(), "no item on the ground");
			h.succeed();
		});
	}

	@GameTest
	public void movesAnUncabledTopWithItsName(GameTestHelper h) {
		tripod(h, 1);
		redTop(h, 1);
		moved(h, true, Tripod.Move.OK);
		ItemStack clone = new ItemStack(ModBlocks.RUBBER_TOP);
		clone.applyComponents(h.getBlockEntity(BASE.above(2), LinkedSpeakerBlockEntity.class).collectComponents());
		h.assertValueEqual(clone.getHoverName().getString(), "FOH", "name");
		h.succeed();
	}

	@GameTest
	public void clicksRaiseAndLower(GameTestHelper h) {
		tripod(h, 1);
		ServerPlayer player = Clicks.player(h);
		Clicks.click(h, player, BASE, ItemStack.EMPTY, false);
		shape(h, 2);
		Clicks.rested(h, BASE);
		Clicks.click(h, player, BASE.above(), ItemStack.EMPTY, false);
		shape(h, 3);
		Clicks.rested(h, BASE);
		Clicks.click(h, player, BASE.above(2), ItemStack.EMPTY, true);
		shape(h, 2);
		Clicks.rested(h, BASE);
		Clicks.click(h, player, BASE, new ItemStack(Items.STICK), false);
		shape(h, 2);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void staysBetweenOneAndThree(GameTestHelper h) {
		tripod(h, 1);
		moved(h, false, Tripod.Move.AT_BOTTOM);
		tripod(h, 3);
		moved(h, true, Tripod.Move.AT_TOP);
		shape(h, 3);
		h.succeed();
	}

	@GameTest
	public void refusesWhenTheCellAboveIsTaken(GameTestHelper h) {
		tripod(h, 1);
		redTop(h, 1);
		h.setBlock(BASE.above(2), Blocks.STONE);
		moved(h, true, Tripod.Move.BLOCKED);
		h.assertBlockPresent(ModBlocks.RUBBER_TOP, BASE.above());
		h.setBlock(BASE.above(2), Blocks.SHORT_GRASS);
		moved(h, true, Tripod.Move.OK);
		h.succeed();
	}

	@GameTest
	public void refusesAnEmptyPlateUnderABlock(GameTestHelper h) {
		tripod(h, 1);
		h.setBlock(BASE.above(), Blocks.STONE);
		moved(h, true, Tripod.Move.BLOCKED);
		shape(h, 1);
		h.succeed();
	}

	@GameTest
	public void refusesWhenTheCableIsTooShort(GameTestHelper h) {
		tripod(h, 1);
		redTop(h, 1);
		// Linked when a little under 12 blocks apart, the longest cable.
		BlockPos far = BASE.above(14);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, far);
		moved(h, true, Tripod.Move.OK);
		CableNetworkGameTest.link(h, far, 0, BASE.above(2), 0, RED);
		moved(h, false, Tripod.Move.CABLE_TOO_SHORT);
		shape(h, 2);
		h.assertValueEqual(cable(h, 2), Optional.of(RED), "cable");
		h.setBlock(far, Blocks.AIR);
		h.setBlock(far.below(), Blocks.AIR);
		h.succeed();
	}

	@GameTest
	public void refusesTwoTops(GameTestHelper h) {
		tripod(h, 2);
		redTop(h, 2);
		h.setBlock(BASE.above(3), ModBlocks.MOLDED_TOP);
		moved(h, true, Tripod.Move.NOT_ONE_TOP);
		moved(h, false, Tripod.Move.NOT_ONE_TOP);
		shape(h, 2);
		h.succeed();
	}

	private static void broken(GameTestHelper h, int part, GameType mode, int tripods) {
		tripod(h, 3);
		redTop(h, 3);
		ServerPlayer player = Clicks.player(h);
		player.setGameMode(mode);
		player.gameMode.destroyBlock(h.absolutePos(BASE.above(part)));
		SharedQueueGameTest.leave(h, player);
		for (int y = 0; y <= 3; y++) {
			h.assertBlockPresent(Blocks.AIR, BASE.above(y));
		}
		h.assertValueEqual(dropped(h, ModBlocks.SPEAKER_TRIPOD.asItem()), tripods, "tripods dropped, part " + part);
		h.assertValueEqual(dropped(h, ModBlocks.RUBBER_TOP.asItem()), 1, "tops dropped, part " + part);
		h.getEntities(EntityTypes.ITEM, BASE, REACH).forEach(item -> item.discard());
	}

	@GameTest
	public void breakingAnyPartGivesOneTripod(GameTestHelper h) {
		for (int part = 0; part < 3; part++) {
			broken(h, part, GameType.SURVIVAL, 1);
			broken(h, part, GameType.CREATIVE, 0);
		}
		h.succeed();
	}

	@GameTest
	public void fallsWithItsFloor(GameTestHelper h) {
		tripod(h, 2);
		h.destroyBlock(BASE.below());
		h.assertBlockPresent(Blocks.AIR, BASE);
		h.assertBlockPresent(Blocks.AIR, BASE.above());
		h.assertValueEqual(dropped(h, ModBlocks.SPEAKER_TRIPOD.asItem()), 1, "tripods dropped");
		h.succeed();
	}

	@GameTest
	public void lowersWithoutPullingAHangingSpeaker(GameTestHelper h) {
		tripod(h, 2);
		LineArrayGameTest.column(h, BASE.above(3), 1, Direction.NORTH);
		moved(h, false, Tripod.Move.OK);
		shape(h, 1);
		h.assertBlockPresent(LineArrayBlocks.SPEAKER, BASE.above(2));
		h.assertBlockPresent(Blocks.AIR, BASE.above());
		h.assertValueEqual(dropped(h, LineArrayBlocks.SPEAKER.asItem()), 0, "speakers dropped");
		h.succeed();
	}

	private static void onPlate(GameTestHelper h, Block block, boolean stands) {
		BlockPos pos = h.absolutePos(BASE.above());
		h.assertValueEqual(block.defaultBlockState().canSurvive(h.getLevel(), pos), stands, block + " on the plate");
	}

	@GameTest
	public void takesNothingButATop(GameTestHelper h) {
		tripod(h, 1);
		onPlate(h, ModBlocks.RUBBER_TOP, true);
		onPlate(h, ModBlocks.MOLDED_TOP, true);
		onPlate(h, ModBlocks.RUBBER_SUB, false);
		onPlate(h, ModBlocks.SPEAKER_TRIPOD, false);
		onPlate(h, Blocks.LANTERN, false);
		h.succeed();
	}

	@GameTest
	public void tripodCraft(GameTestHelper h) {
		Item iron = Items.IRON_INGOT;
		ComponentsGameTest.crafted(h, "speaker_tripod", 1, null, ModItems.PLASTIC_SHEET, null, iron,
				Items.COPPER_INGOT, iron, iron, null, iron);
		h.succeed();
	}
}
