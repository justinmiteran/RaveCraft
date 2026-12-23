package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Line array columns: hanging under a bumper, standing on a festival sub, their limit, their fall and their hitbox. */
public class LineArrayGameTest {
	private static final BlockPos SUB = new BlockPos(1, 1, 1);
	/** Where the bumper of a full column hangs, its last speaker one block above the floor. */
	static final BlockPos BUMPER = new BlockPos(3, 10, 3);
	/** The highest block a full column, its bumper and its ceiling reach. */
	private static final int TOP = 11;
	private static final double BACK_OF_PLACE_8 = 26.541 / 16;

	/** Hangs {@code count} speakers facing {@code facing} under a bumper at {@code bumper}. */
	static void column(GameTestHelper h, BlockPos bumper, int count, Direction facing) {
		h.setBlock(bumper.above(), Blocks.STONE);
		h.setBlock(bumper, LineArrayBlocks.BUMPER.defaultBlockState().setValue(BumperBlock.FACING, facing));
		for (int place = 1; place <= count; place++) {
			h.setBlock(bumper.below(place), LineArrayBlocks.SPEAKER.defaultBlockState()
					.setValue(LineArrayBlock.PLACE, place).setValue(LineArrayBlock.FACING, facing));
		}
	}

	@GameTest
	public void hangsUnderBumper(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 6, 1);
		column(h, bumper, 0, Direction.EAST);
		ServerPlayer player = Clicks.player(h);
		for (int i = 0; i < 3; i++) {
			hang(h, player, bumper.below(i), new ItemStack(LineArrayBlocks.SPEAKER));
		}
		for (int i = 1; i <= 3; i++) {
			assertSpeaker(h, bumper.below(i), i, Direction.EAST);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void standsOnFestivalSub(GameTestHelper h) {
		h.setBlock(SUB.below(), Blocks.STONE);
		h.setBlock(SUB, LineArrayBlocks.FESTIVAL_SUB, Direction.WEST);
		ServerPlayer player = Clicks.player(h);
		for (int i = 0; i < 3; i++) {
			click(h, player, SUB.above(i), new ItemStack(LineArrayBlocks.SPEAKER), false);
		}
		for (int i = 1; i <= 3; i++) {
			assertSpeaker(h, SUB.above(i), ColumnRules.GROUND, Direction.WEST);
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void ninthIsRefused(GameTestHelper h) {
		ServerPlayer player = Clicks.player(h);
		h.setBlock(SUB.below(), Blocks.STONE);
		h.setBlock(SUB, LineArrayBlocks.FESTIVAL_SUB);
		for (int i = 1; i < ColumnRules.MAX_BLOCKS; i++) {
			h.setBlock(SUB.above(i), LineArrayBlocks.SPEAKER);
		}
		click(h, player, SUB.above(ColumnRules.MAX_BLOCKS - 1), new ItemStack(LineArrayBlocks.SPEAKER), false);
		assertSpeaker(h, SUB.above(ColumnRules.MAX_BLOCKS), ColumnRules.GROUND, Direction.NORTH);
		ItemStack onTop = new ItemStack(LineArrayBlocks.SPEAKER);
		click(h, player, SUB.above(ColumnRules.MAX_BLOCKS), onTop, false);
		h.assertBlockPresent(Blocks.AIR, SUB.above(ColumnRules.MAX_BLOCKS + 1));
		h.assertValueEqual(onTop.getCount(), 1, "9th speaker kept on a standing column");

		column(h, BUMPER, ColumnRules.MAX_BLOCKS - 1, Direction.NORTH);
		hang(h, player, BUMPER.below(ColumnRules.MAX_BLOCKS - 1), new ItemStack(LineArrayBlocks.SPEAKER));
		assertSpeaker(h, BUMPER.below(ColumnRules.MAX_BLOCKS), ColumnRules.MAX_BLOCKS, Direction.NORTH);
		ItemStack below = new ItemStack(LineArrayBlocks.SPEAKER);
		hang(h, player, BUMPER.below(ColumnRules.MAX_BLOCKS), below);
		h.assertBlockPresent(Blocks.AIR, BUMPER.below(ColumnRules.MAX_BLOCKS + 1));
		h.assertValueEqual(below.getCount(), 1, "9th speaker kept under a hanging column");
		SharedQueueGameTest.leave(h, player);
		clear(h, SUB);
		clear(h, BUMPER);
		h.succeed();
	}

	@GameTest
	public void refusedWithoutSupport(GameTestHelper h) {
		BlockPos ceiling = new BlockPos(1, 5, 1);
		h.setBlock(ceiling, Blocks.STONE);
		h.setBlock(SUB.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		ItemStack speaker = new ItemStack(LineArrayBlocks.SPEAKER);
		hang(h, player, ceiling, speaker);
		h.assertBlockPresent(Blocks.AIR, ceiling.below());
		click(h, player, SUB.below(), speaker, false);
		h.assertBlockPresent(Blocks.AIR, SUB);
		h.setBlock(SUB, ModBlocks.MOLDED_TOP);
		click(h, player, SUB, speaker, false);
		h.assertBlockPresent(Blocks.AIR, SUB.above());
		h.assertValueEqual(speaker.getCount(), 1, "speaker kept");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void middleBreakDropsBelow(GameTestHelper h) {
		column(h, BUMPER, ColumnRules.MAX_BLOCKS, Direction.NORTH);
		h.getLevel().destroyBlock(h.absolutePos(BUMPER.below(4)), true);
		for (int place = 1; place <= ColumnRules.MAX_BLOCKS; place++) {
			h.assertBlockPresent(place < 4 ? LineArrayBlocks.SPEAKER : Blocks.AIR, BUMPER.below(place));
		}
		h.assertValueEqual(count(h, LineArrayBlocks.SPEAKER, BUMPER.below(6)), 5, "speakers dropped");
		clear(h, BUMPER);
		h.succeed();
	}

	@GameTest
	public void bumperLosingSupportDropsColumn(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 5, 1);
		column(h, bumper, 3, Direction.NORTH);
		h.getLevel().destroyBlock(h.absolutePos(bumper.above()), false);
		for (int i = 0; i <= 3; i++) {
			h.assertBlockPresent(Blocks.AIR, bumper.below(i));
		}
		h.assertValueEqual(count(h, LineArrayBlocks.BUMPER, bumper), 1, "bumper dropped");
		h.assertValueEqual(count(h, LineArrayBlocks.SPEAKER, bumper), 3, "speakers dropped");
		h.succeed();
	}

	@GameTest
	public void fallenSpeakersKeepTheirDyeOrTheirMissingGrille(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 5, 1);
		column(h, bumper, 0, Direction.NORTH);
		ServerPlayer player = Clicks.player(h);
		hang(h, player, bumper, LinkedSpeakerGameTest.dyed(new ItemStack(LineArrayBlocks.SPEAKER)));
		hang(h, player, bumper.below(), new ItemStack(LineArrayBlocks.SPEAKER));
		click(h, player, bumper.below(2), ItemStack.EMPTY, true);
		h.getLevel().destroyBlock(h.absolutePos(bumper.above()), false);
		List<ItemStack> fallen = h.getEntities(EntityTypes.ITEM, bumper, 4).stream().map(ItemEntity::getItem)
				.filter(stack -> stack.is(LineArrayBlocks.SPEAKER.asItem())).toList();
		h.assertTrue(fallen.stream().anyMatch(stack -> stack.has(DataComponents.DYED_COLOR)
				&& stack.get(ModDataComponents.GRILLE)), "one fell with its dyed grille");
		h.assertTrue(fallen.stream().anyMatch(stack -> !stack.get(ModDataComponents.GRILLE)), "one fell bare");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * Place 8 sticks out behind its block by two thirds of a block.
	 *
	 * @param h the test
	 */
	@GameTest
	public void overhangStopsAnEntity(GameTestHelper h) {
		column(h, BUMPER, ColumnRules.MAX_BLOCKS, Direction.NORTH);
		BlockPos last = BUMPER.below(ColumnRules.MAX_BLOCKS);
		Mob pig = h.spawnWithNoFreeWill(EntityTypes.PIG, Vec3.atLowerCornerWithOffset(last, 0.5, 0, 2.5));
		double back = h.absolutePos(last).getZ() + BACK_OF_PLACE_8;
		h.assertTrue(pig.getBoundingBox().minZ > back, "starts behind the speaker");
		pig.move(MoverType.SELF, new Vec3(0, 0, -1));
		double gap = pig.getBoundingBox().minZ - back;
		h.assertTrue(Math.abs(gap) < 0.001, "stopped by the back of the speaker, " + gap + " away");
		clear(h, BUMPER);
		h.succeed();
	}

	@GameTest
	public void grilleComesOff(GameTestHelper h) {
		BlockPos bumper = new BlockPos(1, 5, 1);
		column(h, bumper, 1, Direction.NORTH);
		BlockPos speaker = bumper.below();
		ServerPlayer player = Clicks.player(h);
		click(h, player, speaker, ItemStack.EMPTY, true);
		h.assertBlockProperty(speaker, LineArrayBlock.GRILLE, false);
		h.assertTrue(player.getInventory().contains(new ItemStack(ModItems.SPEAKER_GRILLE)), "grille given back");
		click(h, player, speaker, new ItemStack(ModItems.SPEAKER_GRILLE), false);
		h.assertBlockProperty(speaker, LineArrayBlock.GRILLE, true);
		h.assertBlockProperty(speaker, LineArrayBlock.PLACE, 1);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	private static void assertSpeaker(GameTestHelper h, BlockPos pos, int place, Direction facing) {
		h.assertBlockPresent(LineArrayBlocks.SPEAKER, pos);
		h.assertBlockProperty(pos, LineArrayBlock.PLACE, place);
		h.assertBlockProperty(pos, LineArrayBlock.FACING, facing);
	}

	/** Clicks the bottom face of the block at {@code pos} with {@code stack}. */
	private static void hang(GameTestHelper h, ServerPlayer player, BlockPos pos, ItemStack stack) {
		BlockPos at = h.absolutePos(pos);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(at).add(0, -0.5, 0), Direction.DOWN, at, false));
	}

	/** How many {@code block} items lie around {@code pos}. */
	private static int count(GameTestHelper h, Block block, BlockPos pos) {
		return h.getEntities(EntityTypes.ITEM, pos, 4).stream().map(ItemEntity::getItem)
				.filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
	}

	/** Empties the column at {@code pos}, past the test's bounds, without drops or neighbour updates. */
	static void clear(GameTestHelper h, BlockPos pos) {
		for (int y = TOP; y >= 0; y--) {
			h.getLevel().setBlock(h.absolutePos(pos.atY(y)), Blocks.AIR.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}
}
